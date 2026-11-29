import dev.nexora.core.*;
import dev.nexora.core.fx.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * A rough software view of the world cosmetics: flat ground, no terrain depth, one colour per quad.
 * It checks shape and placement only. Rain and snow are drawn as plain sheets without textures.
 */
final class WorldPreview {
    static final int W = 960, H = 540;

    static void run(Nexora nx, FakePlatform fake) throws Exception {
        WorldEffects effects = new WorldEffects(nx);
        WorldScene scene = new WorldScene(nx, effects);
        shot(nx, scene, "world-aurora", 14000, -90, 32, "sky");
        shot(nx, scene, "world-sunrays", 1800, -90, 28, "sun_rays");
        shot(nx, scene, "world-mist-drift", 14000, 40, 2, "mist", "drift");
        var self = new WorldEffects.Self(); self.y = 64; self.onGround = true; self.z = 5;
        nx.modules.get("jump_circles").enabled = true;
        effects.tick(self);
        self.onGround = false; self.vy = 0.42;
        effects.tick(self);
        self.vy = 0;
        for (int i = 0; i < 4; i++) effects.tick(self);
        shot(nx, scene, "world-jump-circle", 6000, 0, -28, "jump_circles");
        for (int i = 0; i < 40; i++) effects.tick(self);

        // Third person views, from behind and slightly above.
        third(nx, scene, "fx-coins", "coins");
        third(nx, scene, "fx-aura-orbs", "glow");
        choose(nx, "glow", "Helix"); third(nx, scene, "fx-aura-helix", "glow");
        choose(nx, "glow", "Rings"); third(nx, scene, "fx-aura-rings", "glow");

        nx.modules.get("motion_trail").enabled = true;
        self.x = -4; self.z = 0;
        effects.clear();
        for (int i = 0; i <= 20; i++) { self.x = -4 + i * 0.2; self.z = Math.sin(i * 0.25) * 0.9 - 0.9 * Math.sin(5); effects.tick(self); }
        self.x = 0; self.z = 0; effects.tick(self);
        third(nx, scene, "fx-trail", "motion_trail");

        nx.modules.get("blade").enabled = true;
        choose(nx, "blade", "Sparks");
        effects.clear();
        self.holdingSword = true; self.swinging = false; effects.tick(self);
        self.swinging = true; effects.tick(self);
        for (int i = 0; i < 3; i++) effects.tick(self);
        shot(nx, scene, "fx-swing", 6000, 0, -6, "blade");

        for (String style : new String[]{"Burst", "Ring", "Spiral"}) hit(nx, scene, effects, self, "fx-hit-" + style, "hit_effects", style, 3, 3.5);
        for (String style : new String[]{"Pillar", "Nova", "Coin Shower"})
            hit(nx, scene, effects, self, "fx-kill-" + style.replace(' ', '-'), "kill_effect", style, 8, 7);
    }

    private static void hit(Nexora nx, WorldScene scene, WorldEffects effects, WorldEffects.Self self, String name, String module,
                            String style, int ticks, double distance) throws Exception {
        effects.clear();
        nx.modules.get(module).enabled = true;
        choose(nx, module, style);
        if (module.equals("hit_effects")) effects.hit(0, 65.2, distance);
        else effects.eliminated(0, 64, distance);
        for (int i = 0; i < ticks; i++) effects.tick(self);
        shot(nx, scene, name, 14000, 0, -8, module);
    }

    private static void choose(Nexora nx, String module, String value) {
        ((Setting.Choice) nx.modules.get(module).setting("style")).value = value;
    }

    private static void third(Nexora nx, WorldScene scene, String name, String module) throws Exception {
        shot(nx, scene, name, 6000, 0, -14, 4.2, module);
    }

    private static void shot(Nexora nx, WorldScene scene, String name, long time, float yaw, float lookUp, String... modules)
            throws Exception {
        shot(nx, scene, name, time, yaw, lookUp, 0, modules);
    }

    /** back = how far the third person camera sits behind the eyes; 0 is first person. */
    private static void shot(Nexora nx, WorldScene scene, String name, long time, float yaw, float lookUp, double back,
                             String... modules) throws Exception {
        for (var m : nx.modules.all()) if (!(m instanceof dev.nexora.core.hud.HudElement)) m.enabled = false;
        for (String id : modules) nx.modules.get(id).enabled = true;
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        boolean night = time > 13000;
        g.setColor(new Color(night ? 0x070B16 : 0x7FA8DC)); g.fillRect(0, 0, W, H);
        double focal = H / 2.0 / Math.tan(Math.toRadians(35));
        double yawR = Math.toRadians(yaw), pitchR = Math.toRadians(lookUp);
        int horizon = (int) (H / 2 + Math.tan(pitchR) * focal);
        g.setColor(new Color(night ? 0x0C140C : 0x4E6B38)); g.fillRect(0, horizon, W, Math.max(0, H - horizon));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        double fx = -Math.sin(yawR) * Math.cos(pitchR), fy = Math.sin(pitchR), fz = Math.cos(yawR) * Math.cos(pitchR);
        double rx = -Math.cos(yawR), rz = -Math.sin(yawR);
        double ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;

        WorldView view = new WorldView() {
            @Override public int rainHeight(int x, int z) { return 64; }
        };
        view.y = 65.62; view.feetY = 64; view.onGround = true; view.timeOfDay = time; view.ticks = 900;
        view.renderChunks = 8; view.ambient = night ? 0.25f : 1;
        double camX = -fx * back, camY = -fy * back, camZ = -fz * back;
        view.cameraX = camX; view.cameraY = camY; view.cameraZ = camZ;
        // A flat stand-in for the player, drawn first, so it only shows where the effects are.
        if (back > 0) {
            for (double[] box : new double[][]{{-0.25, 0.25, 1.87, 1.38}, {-0.5, 0.5, 1.38, 0.68}, {-0.25, 0.25, 0.68, 0}}) {
                Path2D figure = new Path2D.Double();
                double[][] corners = {{box[0], box[2]}, {box[1], box[2]}, {box[1], box[3]}, {box[0], box[3]}};
                for (int i = 0; i < 4; i++) {
                    double px = rx * corners[i][0] - camX, py = 64 + corners[i][1] - 65.62 - camY, pz = rz * corners[i][0] - camZ;
                    double depth = px * fx + py * fy + pz * fz;
                    double sx = W / 2.0 + (px * rx + pz * rz) / depth * focal;
                    double sy = H / 2.0 - (px * ux + py * uy + pz * uz) / depth * focal;
                    if (i == 0) figure.moveTo(sx, sy); else figure.lineTo(sx, sy);
                }
                figure.closePath();
                g.setColor(new Color(0x303848));
                g.fill(figure);
            }
        }
        scene.render(view, new WorldSink() {
            final float[][] quad = new float[4][];
            final int[] colors = new int[4];
            int n;
            public void begin(int layer) {
                // Solid layers are drawn without blending seams.
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, layer == SOLID
                        ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
            }
            public void end() { }
            public void vertex(float x, float y, float z, float u, float v, int argb) {
                quad[n] = new float[]{x, y, z}; colors[n] = argb;
                if (++n < 4) return;
                n = 0;
                Path2D path = new Path2D.Double();
                for (int i = 0; i < 4; i++) {
                    float[] p = {(float) (quad[i][0] - camX), (float) (quad[i][1] - camY), (float) (quad[i][2] - camZ)};
                    double depth = p[0] * fx + p[1] * fy + p[2] * fz;
                    if (depth < 0.2) return;
                    double sx = W / 2.0 + (p[0] * rx + p[2] * rz) / depth * focal;
                    double sy = H / 2.0 - (p[0] * ux + p[1] * uy + p[2] * uz) / depth * focal;
                    if (i == 0) path.moveTo(sx, sy); else path.lineTo(sx, sy);
                }
                path.closePath();
                int a = 0, r = 0, gr = 0, b = 0;
                for (int c : colors) { a += c >>> 24; r += c >> 16 & 255; gr += c >> 8 & 255; b += c & 255; }
                g.setColor(new Color(r / 4, gr / 4, b / 4, a / 4));
                g.fill(path);
            }
        });
        ImageIO.write(image, "png", new File("docs/preview/" + name + ".png"));
    }
}
