package dev.nexora.core.fx;

import dev.nexora.core.Module;
import dev.nexora.core.Nexora;
import dev.nexora.core.gui.Canvas;

/** Overlay cosmetics drawn beneath the HUD: sky, sun rays, mist, bloom and hit marker. */
public final class ScreenEffects {
    private final Nexora nx;
    private float time;
    private long hitAt = -1;
    private final Module sky, rays, mist, bloom, marker;

    public ScreenEffects(Nexora nx) {
        this.nx = nx;
        sky = nx.modules.get("sky"); rays = nx.modules.get("sun_rays"); mist = nx.modules.get("mist");
        bloom = nx.modules.get("bloom"); marker = nx.modules.get("hit_marker");
    }

    public void hit(long nowMs) { hitAt = nowMs; }

    private int tint(Module m) { return m.color("color", nx.prefs.accentColor()); }

    public void render(Canvas c, float sw, float sh, float dt, long now) {
        time += Math.min(dt, 0.1f);
        float yaw = nx.platform.yaw(), pitch = nx.platform.pitch();
        if (sky.enabled) sky(c, sw, sh, yaw, pitch);
        if (rays.enabled) rays(c, sw, sh, yaw, pitch);
        if (mist.enabled) mist(c, sw, sh);
        if (bloom.enabled) {
            int col = tint(bloom) & 0xFFFFFF;
            float k = (float) bloom.num("intensity");
            for (int i = 0; i < 10; i++) {
                int a = (int) (k * 42 * (1 - i / 10f) * (1 - i / 10f));
                int argb = (a << 24) | col;
                float d = i * 4;
                c.rect(d, d, sw - 2 * d, 4, argb);
                c.rect(d, sh - d - 4, sw - 2 * d, 4, argb);
                c.rect(d, d + 4, 4, sh - 2 * d - 8, argb);
                c.rect(sw - d - 4, d + 4, 4, sh - 2 * d - 8, argb);
            }
        }
        if (marker.enabled && hitAt >= 0) {
            float t = (now - hitAt) / (float) marker.num("duration");
            if (t < 1) {
                int col = Canvas.alpha(tint(marker), 1 - t);
                float r = (float) marker.num("size"), in = r * 0.45f, cx = sw / 2, cy = sh / 2;
                for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2)
                    c.line(cx + sx * in, cy + sy * in, cx + sx * r, cy + sy * r, 1.2f, col);
            }
        }
    }

    private void sky(Canvas c, float sw, float sh, float yaw, float pitch) {
        // Fully visible when looking up, gone when looking below the horizon.
        float vis = Math.max(0, Math.min(1, (15 - pitch) / 55f)) * (float) sky.num("intensity");
        if (vis <= 0.01f) return;
        int a, b;
        switch (sky.pick("preset")) {
            case "Dusk": { a = 0xFFFF7A59; b = 0xFF7B4DFF; break; }
            case "Nebula": { a = 0xFFB45CFF; b = 0xFF2E6BFF; break; }
            case "Custom": { a = tint(sky); b = Canvas.mix(a, 0xFF101A40, 0.5f); break; }
            default: { a = 0xFF35F2A6; b = 0xFF4D6DFF; }
        }
        c.gradient(0, 0, sw, sh * 0.6f, Canvas.alpha(b, vis * 0.32f), b & 0xFFFFFF);
        float speed = (float) sky.num("speed");
        int columns = 48;
        float cw = sw / columns;
        for (int band = 0; band < 2; band++) for (int i = 0; i < columns; i++) {
            float u = i / (float) columns * 6.2832f + yaw * 0.01745f;
            float wave = (float) (Math.sin(u * 1.7f + time * speed * 0.6f + band * 2) + 0.5 * Math.sin(u * 4.1f - time * speed * 0.9f));
            float top = sh * (0.04f + band * 0.11f) + wave * sh * 0.045f;
            float len = sh * (0.13f + 0.04f * (float) Math.sin(u * 3 + time * speed));
            int col = Canvas.mix(a, b, (float) (0.5 + 0.5 * Math.sin(u + time * speed * 0.3f + band)));
            c.gradient(i * cw, top, cw, len * 0.3f, col & 0xFFFFFF, Canvas.alpha(col, vis * 0.34f));
            c.gradient(i * cw, top + len * 0.3f, cw, len * 0.7f, Canvas.alpha(col, vis * 0.34f), col & 0xFFFFFF);
        }
    }

    private void rays(Canvas c, float sw, float sh, float yaw, float pitch) {
        float diff = (float) (((rays.num("direction") - yaw) % 360 + 540) % 360 - 180);
        float facing = Math.max(0, 1 - Math.abs(diff) / 80f);
        float vis = facing * Math.max(0, Math.min(1, (35 - pitch) / 45f)) * (float) rays.num("intensity");
        if (vis <= 0.01f) return;
        float ox = sw / 2 + diff / 80f * sw * 0.75f, oy = -sh * 0.05f - pitch / 90f * sh * 0.4f;
        int col = tint(rays);
        int rows = 36;
        for (int ray = 0; ray < 7; ray++) {
            float slope = (ray - 3) * 0.27f + (float) Math.sin(time * 0.35f + ray * 1.9f) * 0.05f;
            for (int i = 0; i < rows; i++) {
                float d = sh * 0.8f * i / rows, fade = 1 - i / (float) rows, width = 3 + d * 0.05f;
                c.rect(ox + slope * d - width / 2, oy + d, width, sh * 0.8f / rows, Canvas.alpha(col, vis * fade * 0.22f));
            }
        }
    }

    private void mist(Canvas c, float sw, float sh) {
        int col = tint(mist);
        float k = (float) mist.num("intensity"), height = sh * (float) mist.num("height");
        int columns = 32;
        float cw = sw / columns;
        for (int i = 0; i < columns; i++) {
            float wob = (float) (Math.sin(i * 0.45 + time * 0.4) + Math.sin(i * 0.21 - time * 0.27)) * 0.12f;
            float h = height * (1 + wob);
            c.gradient(i * cw, sh - h, cw, h, col & 0xFFFFFF, Canvas.alpha(col, k * 0.55f));
        }
    }
}
