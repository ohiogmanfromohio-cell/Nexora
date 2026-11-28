package dev.nexora.core;

import java.nio.file.Path;
import java.util.function.Consumer;

/** Shared client state. One instance per game. */
public final class Nexora {
    public final Modules modules = new Modules();
    public final Preferences prefs = new Preferences();
    public final ConfigManager config;
    public final Platform platform;
    public final ClickCounter leftClicks = new ClickCounter(), rightClicks = new ClickCounter();
    public final Lang lang;

    public Nexora(Platform platform, Path configDir, Consumer<String> log) {
        this.platform = platform;
        config = new ConfigManager(configDir, modules, prefs, log);
        lang = new Lang(prefs);
        config.loadAll();
    }

    public void changed() { config.markDirty(System.currentTimeMillis()); }

    /** Module keybinds. Returns true if any module was toggled. */
    public boolean toggleByKey(int key) {
        boolean hit = false;
        for (Module m : modules.all()) if (key >= 0 && m.bind.key == key) { m.enabled = !m.enabled; hit = true; }
        if (hit) changed();
        return hit;
    }
}
