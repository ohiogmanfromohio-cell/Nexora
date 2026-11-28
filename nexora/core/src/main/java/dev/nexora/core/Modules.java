package dev.nexora.core;

import java.util.stream.Collectors;
import dev.nexora.core.hud.HudElement;
import java.util.ArrayList;
import java.util.List;

/** Registry of every module. Add new modules here. */
public final class Modules {
    private final List<Module> all = new ArrayList<>();

    public List<Module> all() { return all; }
    public List<Module> in(Category c) { return all.stream().filter(m -> m.category == c).collect(Collectors.toList()); }
    public Module get(String id) {
        for (Module m : all) if (m.id.equals(id)) return m;
        throw new IllegalArgumentException("Unknown module " + id);
    }
    public List<HudElement> hud() { return all.stream().filter(m -> m instanceof HudElement).map(m -> (HudElement) m).collect(Collectors.toList()); }
    public long enabledCount() { return all.stream().filter(m -> m.enabled).count(); }

    private Module module(String id, String name, String desc, Category c) {
        Module m = new Module(id, name, desc, c, false);
        all.add(m);
        return m;
    }
    private HudElement element(String id, String name, String desc, boolean on, float x, float y) {
        HudElement e = new HudElement(id, name, desc, on, x, y);
        all.add(e);
        return e;
    }
    private static Setting.Slider slider(String id, String name, double d, double min, double max, double step) {
        return new Setting.Slider(id, name, d, min, max, step);
    }
    private static Setting.Tint tint() { return new Setting.Tint("color", "Color"); }

    public Modules() {
        Module m;
        m = module("hit_effects", "Hit Effects", "Particles on entities you attack", Category.COMBAT);
        m.add(new Setting.Choice("style", "Style", "Burst", "Burst", "Ring", "Spiral"));
        m.add(tint()); m.add(slider("amount", "Amount", 18, 6, 48, 1)); m.add(slider("size", "Size", 0.8, 0.3, 2, 0.1));

        m = module("kill_effect", "Kill Effect", "Celebrates a target you hit being eliminated", Category.COMBAT);
        m.add(new Setting.Choice("style", "Style", "Pillar", "Pillar", "Nova"));
        m.add(tint()); m.add(slider("size", "Size", 1.2, 0.5, 2.5, 0.1));

        m = module("hit_marker", "Hit Marker", "Brief crosshair flash when you attack", Category.COMBAT);
        m.add(tint()); m.add(slider("size", "Size", 7, 4, 16, 1)); m.add(slider("duration", "Duration (ms)", 220, 80, 600, 20));

        m = module("jump_circles", "Jump Circles", "Circles on the ground when you jump or land", Category.MOVEMENT);
        m.add(new Setting.Choice("style", "Style", "Ring", "Ring", "Double", "Ripple", "Arcs"));
        m.add(tint()); m.add(slider("size", "Size", 1.2, 0.5, 3, 0.1)); m.add(slider("speed", "Animation speed", 1, 0.4, 2.5, 0.1));
        m.add(new Setting.Toggle("jump", "On jump", true)); m.add(new Setting.Toggle("land", "On landing", true));

        m = module("motion_trail", "Motion Trail", "A soft trail behind your character", Category.MOVEMENT);
        m.add(tint()); m.add(slider("size", "Size", 0.7, 0.3, 2, 0.1));

        m = module("drift", "Drift", "Floating wireframe shapes and motes", Category.VISUALS);
        m.add(new Setting.Choice("shape", "Shape", "Mixed", "Mixed", "Cubes", "Diamonds", "Motes"));
        m.add(tint()); m.add(slider("amount", "Amount", 4, 1, 12, 1)); m.add(slider("radius", "Radius", 7, 3, 14, 1));

        m = module("bloom", "Bloom", "Soft screen-edge glow and HUD halo", Category.VISUALS);
        m.add(tint()); m.add(slider("intensity", "Intensity", 0.4, 0.1, 1, 0.05)); m.add(new Setting.Toggle("hud", "HUD halo", true));

        m = module("glow", "Glow", "Cosmetic aura around your own character", Category.PLAYER);
        m.add(tint()); m.add(slider("density", "Density", 3, 1, 10, 1)); m.add(slider("radius", "Radius", 0.7, 0.4, 1.5, 0.1));

        m = module("blade", "Blade Cosmetics", "Swing trail while holding a sword", Category.PLAYER);
        m.add(new Setting.Choice("style", "Style", "Arc", "Arc", "Sparks")); m.add(tint());
        m.add(slider("size", "Size", 0.7, 0.3, 1.5, 0.1));

        m = module("sky", "Sky", "Aurora overlay that appears as you look up", Category.WORLD);
        m.add(new Setting.Choice("preset", "Preset", "Aurora", "Aurora", "Dusk", "Nebula", "Custom"));
        Setting.Choice preset = (Setting.Choice) m.setting("preset");
        m.add(tint()).visibleWhen(() -> preset.is("Custom"));
        m.add(slider("intensity", "Intensity", 0.5, 0.1, 1, 0.05)); m.add(slider("speed", "Animation speed", 1, 0, 3, 0.1));

        m = module("clouds", "Clouds", "Decorative particle clouds overhead", Category.WORLD);
        m.add(new Setting.Choice("style", "Cloud style", "Puffy", "Puffy", "Streaks", "Layered"));
        m.add(slider("coverage", "Coverage", 0.4, 0.1, 1, 0.05)); m.add(slider("height", "Height above you", 14, 6, 24, 1));
        m.add(slider("wind", "Wind", 0.4, -2, 2, 0.1)); m.add(tint());

        m = module("sun_rays", "Sun Rays", "Decorative light beams overlay", Category.WORLD);
        m.add(tint()); m.add(slider("intensity", "Intensity", 0.35, 0.1, 1, 0.05)); m.add(slider("direction", "Sun heading", -90, -180, 180, 5));

        m = module("rain", "Rain", "Client-only cosmetic rain", Category.WORLD);
        m.add(tint()); m.add(slider("density", "Density", 12, 2, 40, 1)); m.add(slider("radius", "Radius", 8, 3, 16, 1));

        m = module("mist", "Mist", "Drifting haze along the lower screen", Category.WORLD);
        m.add(tint()); m.add(slider("intensity", "Intensity", 0.3, 0.1, 0.8, 0.05)); m.add(slider("height", "Screen height", 0.35, 0.15, 0.7, 0.05));

        element("fps", "FPS", "Frames per second", true, 0.01f, 0.02f);
        element("ping", "Ping", "Connection latency", true, 0.01f, 0.09f);
        element("cps", "CPS", "Left and right clicks per second", true, 0.01f, 0.16f);
        element("coords", "Coordinates", "Your X, Y and Z position", true, 0.01f, 0.23f)
                .add(new Setting.Toggle("decimals", "Decimals", false));
        HudElement k = element("keystrokes", "Keystrokes", "Animated movement keys and mouse buttons", true, 0.01f, 0.75f);
        k.add(new Setting.Toggle("space", "Space bar", true));
        k.add(new Setting.Toggle("sprint", "Sprint indicator", false));
        k.add(new Setting.Toggle("sneak", "Sneak indicator", false));
        k.add(new Setting.Toggle("clicks", "CPS on mouse buttons", true));
        HudElement p = element("player_hud", "Player HUD", "Your avatar and selected details", false, 0.99f, 0.02f);
        p.add(new Setting.Toggle("health", "Health", true));
        p.add(new Setting.Toggle("ping_line", "Ping", true));
        p.add(new Setting.Toggle("facing", "Facing", true));
    }
}
