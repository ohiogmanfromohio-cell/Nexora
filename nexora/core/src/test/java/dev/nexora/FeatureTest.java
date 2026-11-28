package dev.nexora;

import static dev.nexora.CoreTest.check;
import static dev.nexora.CoreTest.clickText;
import static dev.nexora.CoreTest.frame;

import dev.nexora.core.*;
import dev.nexora.core.Module;
import dev.nexora.core.VideoOptions.Option;
import dev.nexora.core.fx.*;
import dev.nexora.core.gui.*;
import java.nio.file.*;
import java.util.*;

/** World cosmetics, weather, FPS boost, bloom dimming and crosshairs. */
final class FeatureTest {
    static final class Sink implements WorldSink {
        final List<float[]> vertices = new ArrayList<>();
        final List<Integer> layers = new ArrayList<>();
        int open, current;
        boolean finite = true, uvInRange = true;
        public void begin(int layer) { open++; current = layer; layers.add(layer); }
        public void vertex(float x, float y, float z, float u, float v, int argb) {
            finite &= Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z);
            if (current != COLOR) uvInRange &= u >= 0 && u <= 1 && v >= -1e-3 && v <= 1.001;
            vertices.add(new float[]{x, y, z, u, v, current, argb >>> 24});
        }
        public void end() { open--; }
    }

    static WorldView view(int roof) {
        WorldView v = new WorldView() {
            @Override public int rainHeight(int x, int z) { return roof; }
        };
        v.x = 0.3; v.y = 65.62; v.z = -0.4; v.feetY = 64; v.onGround = true; v.timeOfDay = 3000; v.ticks = 1234; v.partial = 0.4f;
        v.renderChunks = 8;
        return v;
    }

    static final class FakeVideo implements VideoOptions {
        final Map<Option, Integer> values = new EnumMap<>(Option.class);
        int writes, reloads;
        FakeVideo() {
            values.put(Option.RENDER_DISTANCE, 16); values.put(Option.PARTICLES, 0); values.put(Option.GRAPHICS, 1);
            values.put(Option.SMOOTH_LIGHTING, 2); values.put(Option.ENTITY_SHADOWS, 1); values.put(Option.CLOUDS, 2);
        }
        public boolean supports(Option o) { return o != Option.ENTITY_SHADOWS; }
        public int read(Option o) { return values.get(o); }
        public void write(Option o, int v) { values.put(o, v); writes++; }
        public int lowest(Option o) { return o == Option.PARTICLES ? 2 : 0; }
        public void applied(Set<Option> changed) { reloads++; }
    }

    static void settle(VideoOverrides v) { for (int i = 0; i < 12; i++) v.tick(); }

    static void run(CoreTest.Fake fake, NexoraScreen ui, Nexora uiState) throws Exception {
        particles(fake);
        world(fake);
        suppression();
        video(fake);
        bloom(fake);
        crosshairs(fake, ui, uiState);
    }

    private static void particles(CoreTest.Fake fake) throws Exception {
        Nexora w = new Nexora(fake, Files.createTempDirectory("nexora-fx"), s -> { });
        WorldEffects fx = new WorldEffects(w);
        int[] n = {0};
        ParticleSink sink = (a, b, c, e, g, h, rgb, s) -> n[0]++;
        var self = new WorldEffects.Self(); self.onGround = true; self.holdingSword = true;
        for (int i = 0; i < 20; i++) fx.tick(self, sink);
        fx.hit(0, 0, 0, sink); fx.eliminated(0, 0, 0, sink);
        check("disabled effects spawn nothing", n[0] == 0);
        for (String id : List.of("motion_trail", "glow", "blade")) {
            w.modules.get(id).enabled = true;
            n[0] = 0;
            for (int i = 0; i < 40; i++) { self.x += 0.2; self.swinging = i % 10 < 4; fx.tick(self, sink); }
            check("effect emits " + id, n[0] > 0);
            w.modules.get(id).enabled = false;
        }
        for (Module m : w.modules.all()) m.enabled = true;
        w.modules.get("fps_boost").enabled = false;
        int max = 0;
        for (int i = 0; i < 80; i++) { n[0] = 0; self.swinging = i % 2 == 0; fx.tick(self, sink); max = Math.max(max, n[0]); }
        check("particle budget", max <= 400);
        n[0] = 0; fx.hit(0, 0, 0, sink); check("hit effect", n[0] > 0);
        n[0] = 0; fx.eliminated(0, 0, 0, sink); check("kill effect", n[0] > 0);
        w.modules.get("fps_boost").enabled = true;
        n[0] = 0; self.x += 0.3; fx.tick(self, sink); fx.hit(0, 0, 0, sink); fx.eliminated(0, 0, 0, sink);
        check("fps boost pauses particles", n[0] == 0);
    }

    private static void world(CoreTest.Fake fake) throws Exception {
        Nexora w = new Nexora(fake, Files.createTempDirectory("nexora-world"), s -> { });
        WorldEffects fx = new WorldEffects(w);
        WorldScene scene = new WorldScene(w, fx);
        Sink idle = new Sink(); scene.render(view(64), idle);
        check("idle world draws nothing", idle.layers.isEmpty() && !scene.active());

        for (String id : List.of("sky", "sun_rays", "mist", "drift")) {
            w.modules.get(id).enabled = true;
            Sink s = new Sink(); scene.render(view(64), s);
            check("world draws " + id, !s.vertices.isEmpty() && s.vertices.size() % 4 == 0 && s.finite && s.open == 0);
            check("front faces viewer " + id, facing(s));
            check("inside view range " + id, s.vertices.stream().allMatch(p -> Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]) < 8 * 16 * 1.4));
            w.modules.get(id).enabled = false;
        }
        w.modules.get("sun_rays").enabled = true;
        WorldView night = view(64); night.timeOfDay = 18000;
        Sink dark = new Sink(); scene.render(night, dark);
        check("no sun beams at night", dark.vertices.isEmpty());
        WorldView morning = view(64); morning.timeOfDay = 1000;
        Sink east = new Sink(); scene.render(morning, east);
        check("morning sun is in the east", east.vertices.stream().mapToDouble(p -> p[0]).average().orElse(0) > 20);
        w.modules.get("sun_rays").enabled = false;
        check("noon is overhead", SkyMath.celestialAngle(6000, 0) < 0.001f || SkyMath.celestialAngle(6000, 0) > 0.999f);
        check("ambient light", SkyMath.ambient(15, 0, 6000) > 0.99f && SkyMath.ambient(15, 0, 18000) < 0.25f
                && SkyMath.ambient(0, 15, 18000) > 0.99f);

        // Jump circles are real geometry, appear on a jump and expire.
        Module jc = w.modules.get("jump_circles");
        jc.enabled = true;
        var self = new WorldEffects.Self(); self.onGround = true; self.y = 64;
        for (String style : List.of("Ring", "Double", "Ripple", "Arcs")) {
            ((Setting.Choice) jc.setting("style")).value = style;
            self.onGround = true; self.vy = 0; for (int i = 0; i < 40; i++) fx.tick(self, (a, b, c, e, g, h, rgb, s) -> { });
            self.onGround = false; self.vy = 0.42; fx.tick(self, (a, b, c, e, g, h, rgb, s) -> { });
            Sink s = new Sink(); scene.render(view(64), s);
            check("jump circle " + style, !s.vertices.isEmpty() && s.vertices.stream().allMatch(p -> Math.abs(p[1] - (64.04 - 65.62)) < 0.01));
            self.vy = 0; for (int i = 0; i < 40; i++) fx.tick(self, (a, b, c, e, g, h, rgb, z) -> { });
            Sink gone = new Sink(); scene.render(view(64), gone);
            check("jump circle ends " + style, gone.vertices.isEmpty());
        }
        jc.enabled = false;

        Module weather = w.modules.get("weather");
        weather.enabled = true;
        for (String type : List.of("Rain", "Snow")) {
            ((Setting.Choice) weather.setting("type")).value = type;
            for (long tick : new long[]{0, 31, 511, 100000}) {
                WorldView v = view(60); v.ticks = tick;
                Sink s = new Sink(); scene.render(v, s);
                check(type + " uses game texture " + tick, s.layers.contains(type.equals("Snow") ? WorldSink.SNOW : WorldSink.RAIN)
                        && s.uvInRange && s.finite && !s.vertices.isEmpty() && s.open == 0);
            }
        }
        Sink indoors = new Sink(); scene.render(view(90), indoors);
        check("no weather under a high roof", indoors.vertices.stream().noneMatch(p -> p[5] != WorldSink.COLOR));
        Sink roofed = new Sink(); scene.render(view(68), roofed);
        check("weather stays above the roof", roofed.vertices.stream().filter(p -> p[5] != WorldSink.COLOR).allMatch(p -> p[1] >= 68 - 65.62 - 0.01));

        for (Module m : w.modules.all()) m.enabled = true;
        check("fps boost pauses world", !scene.active());
        w.modules.get("fps_boost").enabled = false;
        Sink all = new Sink(); scene.render(view(60), all);
        check("everything together", all.finite && all.open == 0 && scene.quads() < 20000);
    }

    /** Counter-clockwise as seen from the origin. */
    private static boolean facing(Sink s) {
        for (int i = 0; i < s.vertices.size(); i += 4) {
            float[] a = s.vertices.get(i), b = s.vertices.get(i + 1), c = s.vertices.get(i + 2), d = s.vertices.get(i + 3);
            double ux = c[0] - a[0], uy = c[1] - a[1], uz = c[2] - a[2], vx = d[0] - b[0], vy = d[1] - b[1], vz = d[2] - b[2];
            double dot = (uy * vz - uz * vy) * (a[0] + c[0]) + (uz * vx - ux * vz) * (a[1] + c[1]) + (ux * vy - uy * vx) * (a[2] + c[2]);
            if (dot > 1e-3) return false;
        }
        return true;
    }

    private static void suppression() {
        float[] game = {0.8f};
        WeatherSuppressor.Rain rain = new WeatherSuppressor.Rain() {
            public float get() { return game[0]; }
            public void set(float v) { game[0] = v; }
        };
        WeatherSuppressor w = new WeatherSuppressor();
        w.tick(false, rain); check("weather untouched when off", game[0] == 0.8f);
        w.tick(true, rain); w.tick(true, rain); check("real rain hidden", game[0] == 0);
        w.tick(false, rain); check("real rain restored", game[0] == 0.8f);
        w.tick(true, rain); game[0] = 0.5f; w.tick(true, rain); w.tick(false, rain);
        check("newer server value restored", game[0] == 0.5f);
        w.tick(true, rain); w.forget(); w.tick(false, rain);
        check("old world value not carried over", game[0] == 0);
    }

    private static void video(CoreTest.Fake fake) throws Exception {
        Path dir = Files.createTempDirectory("nexora-video");
        Nexora nx = new Nexora(fake, dir, s -> { });
        FakeVideo game = new FakeVideo();
        Map<Option, Integer> original = new EnumMap<>(game.values);
        VideoOverrides v = new VideoOverrides(nx, game, dir, s -> { });
        settle(v);
        check("video untouched by default", game.writes == 0 && !Files.exists(dir.resolve("video-backup.json")));
        check("unsupported option hidden", !nx.modules.get("fps_boost").setting("shadows").isVisible());

        Module boost = nx.modules.get("fps_boost");
        boost.enabled = true; v.tick(); v.tick();
        check("waits for settings to settle", game.writes == 0);
        settle(v);
        check("boost lowers settings", game.read(Option.RENDER_DISTANCE) == 6 && game.read(Option.PARTICLES) == 2
                && game.read(Option.GRAPHICS) == 0 && game.read(Option.SMOOTH_LIGHTING) == 0 && game.read(Option.CLOUDS) == 0);
        check("unsupported option untouched", game.read(Option.ENTITY_SHADOWS) == 1);
        check("backup written", Files.exists(dir.resolve("video-backup.json")));
        int writes = game.writes;
        settle(v); check("no repeated writes", game.writes == writes && game.reloads == 1);
        ((Setting.Slider) boost.setting("distance")).set(8); settle(v);
        check("slider raises own cap", game.read(Option.RENDER_DISTANCE) == 8);
        game.values.put(Option.RENDER_DISTANCE, 4); settle(v);
        check("player may go lower", game.read(Option.RENDER_DISTANCE) == 4);
        ((Setting.Toggle) boost.setting("particles")).value = false; settle(v);
        check("unticking restores one setting", game.read(Option.PARTICLES) == 0);

        // Restart while boosted: the backup survives and still restores the player's values.
        VideoOverrides again = new VideoOverrides(nx, game, dir, s -> { });
        boost.enabled = false; settle(again);
        check("restore after restart", game.values.equals(original) && !Files.exists(dir.resolve("video-backup.json")));

        game.values.put(Option.RENDER_DISTANCE, 4);
        boost.enabled = true; settle(again);
        check("never raises render distance", game.read(Option.RENDER_DISTANCE) == 4);
        boost.enabled = false; settle(again);
        game.values.put(Option.RENDER_DISTANCE, 16);

        Module noClouds = nx.modules.get("no_clouds");
        noClouds.enabled = true; settle(again);
        check("clouds toggle alone", game.read(Option.CLOUDS) == 0 && game.read(Option.RENDER_DISTANCE) == 16);
        boost.enabled = true; settle(again); boost.enabled = false; settle(again);
        check("clouds stay off after boost", game.read(Option.CLOUDS) == 0);
        noClouds.enabled = false; settle(again);
        check("clouds come back", game.values.equals(original));
    }

    private static void bloom(CoreTest.Fake fake) throws Exception {
        Nexora nx = new Nexora(fake, Files.createTempDirectory("nexora-bloom"), s -> { });
        fake.light = 1;
        check("full bloom by day", Math.abs(nx.glowScale(1000) - 1) < 0.001f);
        fake.light = 0.2f;
        float soon = nx.glowScale(1016), later = soon;
        for (int i = 1; i <= 200; i++) later = nx.glowScale(1016 + i * 16);
        check("bloom eases down at night", soon > 0.9f && Math.abs(later - 0.25f) < 0.01f);
        CoreTest.Rec dim = new CoreTest.Rec(), bright = new CoreTest.Rec();
        new ScreenEffects(nx).render(dim, 760, 460, 10_000);
        nx.modules.get("bloom").enabled = true;
        new ScreenEffects(nx).render(bright, 760, 460, 10_000);
        check("edge glow off by default", dim.rects == 0 && bright.rects == 0);
        ((Setting.Toggle) nx.modules.get("bloom").setting("edge")).value = true;
        nx.modules.get("hit_marker").enabled = true;
        ScreenEffects se = new ScreenEffects(nx); se.hit(100);
        CoreTest.Rec sc = new CoreTest.Rec(); se.render(sc, 760, 460, 110);
        check("screen effects draw", sc.rects > 40);
        fake.light = 1;
    }

    private static void crosshairs(CoreTest.Fake fake, NexoraScreen ui, Nexora nx) throws Exception {
        Module m = nx.modules.get("crosshair");
        m.reset();
        for (String name : Crosshairs.PRESETS) {
            Setting.Pixels p = Crosshairs.preset(name);
            check("preset has pixels " + name, !p.isEmpty());
            boolean sideways = true;
            for (int y = 0; y < p.size; y++) for (int x = 0; x < p.size; x++) sideways &= p.get(x, y) == p.get(p.size - 1 - x, y);
            check("preset is centred " + name, sideways);
        }
        CrosshairArt art = new CrosshairArt(nx);
        CoreTest.Rec off = new CoreTest.Rec(); art.render(off, 760, 460);
        check("crosshair off draws nothing", off.rects == 0 && !art.replacesVanilla());

        ui.go(NexoraScreen.Page.CROSSHAIR);
        check("crosshair page", frame(ui).find("Use my crosshair") != null && frame(ui).clips == 0);
        check("pick preset", clickText(ui, "Circle Dot") && m.pick("style").equals("Circle Dot"));
        check("copy preset to slot", clickText(ui, "Slot 2") && m.pick("style").equals("Custom 2"));
        Setting.Pixels two = (Setting.Pixels) m.setting("custom2");
        check("slot holds the copy", two.save().equals(Crosshairs.preset("Circle Dot").save()));
        check("overwrite asks first", clickText(ui, "Circle") && clickText(ui, "Slot 2") && m.pick("style").equals("Circle")
                && two.save().equals(Crosshairs.preset("Circle Dot").save()) && clickText(ui, "Replace?")
                && two.save().equals(Crosshairs.preset("Circle").save()));
        check("clear asks first", clickText(ui, "Clear drawing") && !two.isEmpty() && clickText(ui, "Confirm?") && two.isEmpty());
        check("blank slot keeps vanilla", !(m.enabled = true) || !new CrosshairArt(nx).replacesVanilla());

        // Painting: find the grid from its title (grid starts 16 units below it, centred in a 210 wide card).
        var title = frame(ui).find("Draw your crosshair");
        float cell = 11, gx = title.x() - 10 + (210 - cell * 15) / 2, gy = title.y() + 16;
        ui.mouseDown(gx + cell * 2.5f, gy + cell * 3.5f, 0);
        ui.mouseUp();
        check("paint with mirror", two.get(2, 3) && two.get(12, 3) && two.get(2, 11) && two.get(12, 11));
        ui.mouseDown(gx + cell * 2.5f, gy + cell * 3.5f, 1);
        ui.mouseUp();
        check("right click erases", two.isEmpty());
        check("mirror switch label", frame(ui).find("Mirror drawing") != null);
        var mirror = frame(ui).find("Mirror drawing");
        CoreTest.click(ui, mirror.x() - 10 + 210 - 21, mirror.y() + 3);
        frame(ui);
        ui.mouseDown(gx + cell * 1.5f, gy + cell * 7.5f, 0);
        ui.mouseDrag(gx + cell * 9.5f, gy + cell * 7.5f);
        ui.mouseUp();
        boolean line = true;
        for (int x = 1; x <= 9; x++) line &= two.get(x, 7);
        check("drag draws a gapless line", line && !two.get(13, 7) && !two.get(10, 7));

        nx.config.flush();
        art = new CrosshairArt(nx);
        CoreTest.Rec drawn = new CoreTest.Rec(); art.render(drawn, 760, 460);
        check("custom crosshair draws", drawn.rects > 0 && art.replacesVanilla());
        Path dir = Files.createTempDirectory("nexora-xhair");
        Nexora a = new Nexora(fake, dir, s -> { });
        ((Setting.Pixels) a.modules.get("crosshair").setting("custom3")).set(4, 5, true);
        a.config.flush();
        Nexora reloaded = new Nexora(fake, dir, s -> { });
        check("drawing persists", ((Setting.Pixels) reloaded.modules.get("crosshair").setting("custom3")).get(4, 5));
        check("drawing not searchable", Search.find(nx.modules, "custom 1", 5).isEmpty());
        fake.cooldown = false;
        check("cooldown bar hidden without cooldown", frame(ui).find("Attack cooldown bar") == null);
        fake.cooldown = true;
        m.reset();
    }
}
