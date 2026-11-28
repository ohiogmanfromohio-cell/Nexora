package dev.nexora.core.fx;

import dev.nexora.core.*;
import dev.nexora.core.Module;
import java.util.*;

/** Geometry for the world-space cosmetics. Called once per game tick. */
public final class WorldEffects {
    /** Snapshot of the local player, filled in by the platform layer. */
    public static final class Self {
        public double x, y, z, vy, eyeY;
        public float yaw;
        public boolean onGround, swinging, holdingSword, flying;
    }

    private static final int BUDGET = 400;
    private static final class Circle {
        double x, y, z; int age; final int life;
        Circle(double x, double y, double z, int life) { this.x = x; this.y = y; this.z = z; this.life = life; }
    }

    private final Nexora nx;
    private final Random rng = new Random();
    private final List<Circle> circles = new ArrayList<>();
    private ParticleSink sink;
    private int used;
    private long tick;
    private boolean wasGround = true, wasSwinging;
    private double lastX, lastY, lastZ;
    private boolean primed;

    public WorldEffects(Nexora nx) { this.nx = nx; }

    public void clear() { circles.clear(); primed = false; }

    private Module on(String id) { Module m = nx.modules.get(id); return m.enabled ? m : null; }
    private int rgb(Module m) { return m.color("color", nx.prefs.accentColor()) & 0xFFFFFF; }

    private void p(double x, double y, double z, double vx, double vy, double vz, int rgb, float size) {
        if (used >= BUDGET) return;
        used++;
        sink.dust(x, y, z, vx, vy, vz, rgb, size);
    }

    private void ring(double x, double y, double z, double r, int points, double phase, double arc, int rgb, float size) {
        for (int i = 0; i < points; i++) {
            double a = phase + arc * i / points;
            p(x + Math.cos(a) * r, y, z + Math.sin(a) * r, 0, 0, 0, rgb, size);
        }
    }

    public void tick(Self s, ParticleSink out) {
        sink = out;
        used = 0;
        tick++;
        if (!primed) { wasGround = s.onGround; lastX = s.x; lastY = s.y; lastZ = s.z; primed = true; }
        jumpCircles(s);
        trail(s);
        glow(s);
        blade(s);
        drift(s);
        clouds(s);
        rain(s);
        wasGround = s.onGround; wasSwinging = s.swinging;
        lastX = s.x; lastY = s.y; lastZ = s.z;
    }

    private void jumpCircles(Self s) {
        Module m = on("jump_circles");
        if (m == null) { circles.clear(); return; }
        double speed = m.num("speed");
        int life = Math.max(4, (int) Math.round(12 / speed));
        boolean jumped = wasGround && !s.onGround && s.vy > 0.1 && !s.flying;
        boolean landed = !wasGround && s.onGround && !s.flying;
        if (jumped && m.on("jump")) circles.add(new Circle(s.x, lastY + 0.06, s.z, life));
        if (landed && m.on("land")) circles.add(new Circle(s.x, s.y + 0.06, s.z, life));
        double size = m.num("size");
        int color = rgb(m);
        String style = m.pick("style");
        for (Iterator<Circle> it = circles.iterator(); it.hasNext(); ) {
            Circle k = it.next();
            double t = (k.age + 1.0) / k.life, r = 0.25 + size * (1 - (1 - t) * (1 - t));
            if (k.age % 2 == 0) switch (style) {
                case "Double": { ring(k.x, k.y, k.z, r, 28, 0, Math.PI * 2, color, 0.55f); ring(k.x, k.y, k.z, r * 0.6, 18, 0, Math.PI * 2, color, 0.45f); break; }
                case "Ripple": { for (int i = 0; i < 3; i++) if (r - i * 0.3 > 0.1) ring(k.x, k.y, k.z, r - i * 0.3, 22 - i * 4, 0, Math.PI * 2, color, 0.55f - i * 0.12f); break; }
                case "Arcs": { for (int i = 0; i < 3; i++) ring(k.x, k.y, k.z, r, 9, t * 3 + i * Math.PI * 2 / 3, Math.PI / 2.4, color, 0.6f); break; }
                default: ring(k.x, k.y, k.z, r, 32, 0, Math.PI * 2, color, 0.6f);
            }
            if (++k.age >= k.life) it.remove();
        }
    }

    private void trail(Self s) {
        Module m = on("motion_trail");
        if (m == null) return;
        double dx = s.x - lastX, dy = s.y - lastY, dz = s.z - lastZ, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 0.05 || d > 5) return;
        for (int i = 0; i < 3; i++) {
            double f = i / 3.0;
            p(lastX + dx * f, lastY + 0.15 + dy * f, lastZ + dz * f, 0, 0, 0, rgb(m), (float) m.num("size"));
        }
    }

    private void glow(Self s) {
        Module m = on("glow");
        if (m == null) return;
        int n = (int) m.num("density");
        double r = m.num("radius");
        for (int i = 0; i < n; i++) {
            double a = tick * 0.22 + i * Math.PI * 2 / n;
            double h = 0.1 + 0.8 * (0.5 + 0.5 * Math.sin(tick * 0.09 + i * 2.1));
            p(s.x + Math.cos(a) * r, s.y + h * 1.8, s.z + Math.sin(a) * r, 0, 0, 0, rgb(m), 0.45f);
        }
    }

    private void blade(Self s) {
        Module m = on("blade");
        if (m == null || !s.holdingSword || !s.swinging || wasSwinging) return;
        double yaw = Math.toRadians(s.yaw), size = m.num("size");
        boolean sparks = m.pick("style").equals("Sparks");
        for (int i = 0; i <= 14; i++) {
            double a = yaw + Math.toRadians(-55 + i * 110 / 14.0);
            double x = s.x - Math.sin(a) * 1.5, z = s.z + Math.cos(a) * 1.5;
            double y = s.eyeY - 0.15 - i * 0.035;
            double j = sparks ? 0.18 : 0;
            p(x + (rng.nextDouble() - 0.5) * j, y + (rng.nextDouble() - 0.5) * j, z + (rng.nextDouble() - 0.5) * j,
                    0, 0, 0, rgb(m), (float) size * (sparks ? 0.5f : 0.8f));
        }
    }

    private static final double[][] CUBE = {{-1,-1,-1},{1,-1,-1},{1,-1,1},{-1,-1,1},{-1,1,-1},{1,1,-1},{1,1,1},{-1,1,1}};
    private static final int[][] CUBE_E = {{0,1},{1,2},{2,3},{3,0},{4,5},{5,6},{6,7},{7,4},{0,4},{1,5},{2,6},{3,7}};
    private static final double[][] OCT = {{1.4,0,0},{-1.4,0,0},{0,1.6,0},{0,-1.6,0},{0,0,1.4},{0,0,-1.4}};
    private static final int[][] OCT_E = {{0,2},{2,1},{1,3},{3,0},{4,2},{2,5},{5,3},{3,4},{0,4},{4,1},{1,5},{5,0}};

    private void drift(Self s) {
        Module m = on("drift");
        if (m == null || tick % 5 != 0) return;
        int n = (int) m.num("amount");
        double radius = m.num("radius");
        String shape = m.pick("shape");
        if (shape.equals("Motes")) {
            for (int i = 0; i < n * 2; i++)
                p(s.x + (rng.nextDouble() * 2 - 1) * radius, s.y + rng.nextDouble() * 4, s.z + (rng.nextDouble() * 2 - 1) * radius,
                        0, 0.02, 0, rgb(m), 0.6f);
            return;
        }
        for (int i = 0; i < n; i++) {
            // Anchored to a slowly orbiting position derived from the index.
            double a = i * 2.399963 + tick * 0.004;
            double d = radius * (0.5 + 0.5 * ((i * 0.618) % 1));
            double cx = s.x + Math.cos(a) * d, cz = s.z + Math.sin(a) * d;
            double cy = s.y + 1.6 + ((i * 0.37) % 1) * 2 + Math.sin(tick * 0.03 + i) * 0.35;
            boolean cube = shape.equals("Cubes") || (shape.equals("Mixed") && i % 2 == 0);
            double[][] v = cube ? CUBE : OCT;
            double spin = tick * 0.04 + i, cos = Math.cos(spin), sin = Math.sin(spin), sc = 0.22;
            for (int[] e : cube ? CUBE_E : OCT_E) for (int k = 0; k < 4; k++) {
                double f = k / 4.0;
                double lx = v[e[0]][0] + (v[e[1]][0] - v[e[0]][0]) * f, ly = v[e[0]][1] + (v[e[1]][1] - v[e[0]][1]) * f,
                        lz = v[e[0]][2] + (v[e[1]][2] - v[e[0]][2]) * f;
                p(cx + (lx * cos - lz * sin) * sc, cy + ly * sc, cz + (lx * sin + lz * cos) * sc, 0, 0, 0, rgb(m), 0.3f);
            }
        }
    }

    private void clouds(Self s) {
        Module m = on("clouds");
        if (m == null || tick % 8 != 0) return;
        String style = m.pick("style");
        int count = 1 + (int) Math.round(m.num("coverage") * 6);
        double height = m.num("height"), drift = tick * m.num("wind") * 0.03;
        for (int i = 0; i < count; i++) {
            double cx = s.x + wrap(i * 11.7 + drift - s.x, 28), cz = s.z + wrap(i * 7.3 - s.z, 28);
            double cy = Math.floor(s.y / 4) * 4 + height + (style.equals("Layered") ? (i % 3) * 1.6 : 0);
            double lenX = style.equals("Streaks") ? 7 : 2.8, lenZ = style.equals("Streaks") ? 0.6 : 2;
            for (int k = 0; k < 14; k++) {
                // Seeded offsets keep each cloud's silhouette stable between refreshes.
                double ox = frac(i * 31.1 + k * 0.7548) * 2 - 1, oz = frac(i * 17.3 + k * 0.5698) * 2 - 1;
                double oy = style.equals("Puffy") ? frac(k * 0.31) * 0.9 * (1 - Math.abs(ox)) : 0;
                p(cx + ox * lenX, cy + oy, cz + oz * lenZ, 0, 0, 0, rgb(m), 4f);
            }
        }
    }

    static double wrap(double v, double span) { return ((v % span) + span * 1.5) % span - span / 2; }
    private static double frac(double v) { return v - Math.floor(v); }

    private void rain(Self s) {
        Module m = on("rain");
        if (m == null) return;
        double r = m.num("radius");
        for (int i = 0; i < (int) m.num("density"); i++) {
            double x = s.x + (rng.nextDouble() * 2 - 1) * r, z = s.z + (rng.nextDouble() * 2 - 1) * r;
            double y = s.y + 1 + rng.nextDouble() * 5;
            // Dust particles fall too slowly for rain, so each drop is drawn as a short vertical streak.
            for (int k = 0; k < 3; k++) p(x, y + k * 0.12, z, 0, -1.5, 0, rgb(m), 0.3f);
        }
    }

    public void hit(double x, double y, double z, ParticleSink out) {
        Module m = on("hit_effects");
        if (m == null) return;
        sink = out; used = 0;
        int n = (int) m.num("amount"), color = rgb(m);
        float size = (float) m.num("size");
        switch (m.pick("style")) {
            case "Ring": ring(x, y, z, 0.7, n, 0, Math.PI * 2, color, size); break;
            case "Spiral": { for (int i = 0; i < n; i++) { double a = i * 0.55; p(x + Math.cos(a) * 0.6, y - 0.7 + 1.4 * i / n, z + Math.sin(a) * 0.6, 0, 0, 0, color, size); } break; }
            default: { for (int i = 0; i < n; i++) p(x + rng.nextGaussian() * 0.3, y + rng.nextGaussian() * 0.35, z + rng.nextGaussian() * 0.3, 0, 0, 0, color, size); }
        }
    }

    public void eliminated(double x, double y, double z, ParticleSink out) {
        Module m = on("kill_effect");
        if (m == null) return;
        sink = out; used = 0;
        int color = rgb(m);
        float size = (float) m.num("size");
        if (m.pick("style").equals("Nova")) {
            for (int i = 0; i < 120; i++) {
                double yy = 1 - 2 * (i + 0.5) / 120, r = Math.sqrt(1 - yy * yy), a = i * 2.399963;
                p(x + Math.cos(a) * r * 1.4 * size, y + 1 + yy * 1.4 * size, z + Math.sin(a) * r * 1.4 * size, 0, 0, 0, color, size);
            }
        } else {
            for (int i = 0; i < 90; i++) { double a = i * 0.42; p(x + Math.cos(a) * 0.45, y + i * 0.05 * size, z + Math.sin(a) * 0.45, 0, 0, 0, color, size); }
            ring(x, y + 0.1, z, 1.3 * size, 40, 0, Math.PI * 2, color, size);
        }
    }
}
