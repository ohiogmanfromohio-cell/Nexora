package dev.nexora.core.fx;

import dev.nexora.core.*;
import dev.nexora.core.Module;
import java.util.*;

/** Particle cosmetics and jump-circle timing. Called once per game tick. */
public final class WorldEffects {
    /** Snapshot of the local player, filled in by the platform layer. */
    public static final class Self {
        public double x, y, z, vy, eyeY;
        public float yaw;
        public boolean onGround, swinging, holdingSword, flying;
    }

    private static final int BUDGET = 400;
    static final class Circle {
        final double x, y, z; final int life; int age;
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

    List<Circle> circles() { return circles; }

    private Module on(String id) {
        Module m = nx.modules.get(id);
        return m.enabled && !nx.effectsPaused() ? m : null;
    }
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
        wasGround = s.onGround; wasSwinging = s.swinging;
        lastX = s.x; lastY = s.y; lastZ = s.z;
    }

    /** Tracks when circles start and expire; WorldScene draws them. */
    private void jumpCircles(Self s) {
        Module m = on("jump_circles");
        if (m == null) { circles.clear(); return; }
        for (Iterator<Circle> it = circles.iterator(); it.hasNext(); ) {
            Circle k = it.next();
            if (++k.age >= k.life) it.remove();
        }
        int life = Math.max(4, (int) Math.round(12 / m.num("speed")));
        boolean jumped = wasGround && !s.onGround && s.vy > 0.1 && !s.flying;
        boolean landed = !wasGround && s.onGround && !s.flying;
        if (jumped && m.on("jump")) circles.add(new Circle(s.x, lastY + 0.04, s.z, life));
        if (landed && m.on("land")) circles.add(new Circle(s.x, s.y + 0.04, s.z, life));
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
