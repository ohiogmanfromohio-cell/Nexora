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
        effects.tick(self, (a, b, c, d, e, f, g, h) -> { });
        self.onGround = false; self.vy = 0.42;
        effects.tick(self, (a, b, c, d, e, f, g, h) -> { });
        self.vy = 0;
        for (int i = 0; i < 4; i++) effects.tick(self, (a, b, c, d, e, f, g, h) -> { });
        shot(nx, scene, "world-jump-circle", 6000, 0, -28, "jump_circles");
    }

    private static void shot(Nexora nx, WorldScene scene, String name, long time, float yaw, float lookUp, String... modules)
            throws Exception {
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
        scene.render(view, new WorldSink() {
            final float[][] quad = new float[4][];
            final int[] colors = new int[4];
            int n;
            public void begin(int layer) { }
            public void end() { }
            public void vertex(float x, float y, float z, float u, float v, int argb) {
                quad[n] = new float[]{x, y, z}; colors[n] = argb;
                if (++n < 4) return;
                n = 0;
                Path2D path = new Path2D.Double();
                for (int i = 0; i < 4; i++) {
                    float[] p = quad[i];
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
