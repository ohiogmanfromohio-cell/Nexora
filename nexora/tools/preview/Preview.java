import dev.nexora.core.*;
import dev.nexora.core.gui.*;
import dev.nexora.core.hud.*;
import dev.nexora.core.fx.ScreenEffects;
import java.awt.*;
import java.io.File;
import java.nio.file.*;
import javax.imageio.ImageIO;

public class Preview {
    static final int W = 760, H = 460;

    static void backdrop(Java2DCanvas c) {
        c.gradient(0, 0, W, H * .65f, 0xFF5B7FB5, 0xFF9CB6D6);
        c.gradient(0, H * .65f, W, H * .35f, 0xFF4B6B3A, 0xFF2C3F24);
    }

    static void save(Java2DCanvas c, String name) throws Exception {
        ImageIO.write(c.image, "png", new File("docs/preview/" + name + ".png"));
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("docs/preview"));
        var fake = new FakePlatform();
        var nx = new Nexora(fake, Files.createTempDirectory("nx"), s -> { });
        var hud = new HudRenderer(nx);
        var ui = new NexoraScreen(nx, hud, () -> { });
        for (String id : new String[]{"jump_circles", "drift", "hit_effects", "clouds"}) nx.modules.get(id).enabled = true;
        nx.config.addFriend("Alex"); nx.config.addFriend("Notch");
        nx.config.stats.tick(0, java.time.LocalDate.now());
        for (int t = 1; t <= 400; t++) nx.config.stats.tick(t * 5000L, java.time.LocalDate.now());

        for (var page : NexoraScreen.Page.values()) {
            ui.go(page);
            if (page == NexoraScreen.Page.WORLD) ui.reveal(nx.modules.get("clouds"));
            if (page == NexoraScreen.Page.MOVEMENT) ui.reveal(nx.modules.get("jump_circles"));
            Java2DCanvas c = null;
            for (int f = 0; f < 90; f++) {
                fake.fps = 140 + (int) (14 * Math.sin(f / 4.0));
                c = new Java2DCanvas(W, H, 2);
                backdrop(c);
                ui.render(c, W, H, -1, -1, f < 60 ? 0.5f : 0.1f);
            }
            save(c, "gui-" + page.name().toLowerCase());
        }
        nx.modules.get("player_hud").enabled = true;
        var keys = nx.modules.get("keystrokes");
        ((Setting.Toggle) keys.setting("sprint")).value = true;
        ((Setting.Toggle) keys.setting("sneak")).value = true;
        fake.down.add(Platform.Input.FORWARD); fake.down.add(Platform.Input.ATTACK_BUTTON);
        long now = 10_000;
        for (int i = 0; i < 7; i++) nx.leftClicks.click(now - i * 100);
        var c = new Java2DCanvas(W, H, 2);
        backdrop(c);
        for (int i = 0; i < 20; i++) hud.render(c = fresh(), W, H, 0.05f, now);
        save(c, "hud");
        var ed = new HudEditor(nx, hud, () -> { });
        for (int i = 0; i < 20; i++) ed.render(c = fresh(), W, H, 0, 0, 0.05f, now);
        var k = (HudElement) keys;
        ed.mouseDown(k.lastX + 5, k.lastY + 5, 0); ed.mouseUp();
        for (int i = 0; i < 20; i++) ed.render(c = fresh(), W, H, 0, 0, 0.05f, now);
        save(c, "hud-editor");
        nx.modules.get("sky").enabled = true; nx.modules.get("mist").enabled = true;
        var fx = new ScreenEffects(nx);
        c = fresh(); fx.render(c, W, H, 0.05f, now); hud.render(c, W, H, 1f, now);
        save(c, "screen-effects");
    }

    static Java2DCanvas fresh() throws Exception { var c = new Java2DCanvas(W, H, 2); backdrop(c); return c; }
}
