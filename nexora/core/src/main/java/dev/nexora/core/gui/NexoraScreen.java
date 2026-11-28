package dev.nexora.core.gui;

import dev.nexora.core.*;
import dev.nexora.core.Module;
import dev.nexora.core.hud.HudRenderer;
import java.util.*;

/** The main NEXORA window: sidebar, search, and ten pages. */
public final class NexoraScreen extends Widgets {
    public enum Page {
        HOME("Home", null), COMBAT("Combat", Category.COMBAT), MOVEMENT("Movement", Category.MOVEMENT),
        VISUALS("Visuals", Category.VISUALS), PLAYER("Player", Category.PLAYER), WORLD("World", Category.WORLD),
        HUD("HUD", Category.HUD), SKIN("Skin", null), FRIENDS("Friends", null), SETTINGS("Settings", null);
        final String title;
        final Category category;
        Page(String t, Category c) { title = t; category = c; }
    }

    private final HudRenderer preview;
    private final Runnable openEditor;
    private Page page = Page.HOME;
    private final Set<String> expanded = new HashSet<>();
    private final float[] scroll = new float[Page.values().length];
    private float maxScroll;
    private String highlight, reveal;
    private float highlightTime;
    private boolean skinLayer = true;
    private String confirm = "";
    private String status = "";
    private final float[] fpsHistory = new float[60];
    private int fpsCount;
    private float fpsTimer = 1;

    public NexoraScreen(Nexora nx, HudRenderer preview, Runnable openEditor) {
        super(nx);
        this.preview = preview;
        this.openEditor = openEditor;
    }

    public Page page() { return page; }
    public boolean isExpanded(String moduleId) { return expanded.contains(moduleId); }
    /** True while a keybind capture or text field should receive keys before global shortcuts. */
    public boolean wantsKeys() { return capturing != null || focus != null; }

    public void opened() { animFrom("open", 0); focus = null; capturing = null; fields.remove("search"); }

    public void go(Page p) {
        if (p == page) return;
        page = p;
        confirm = "";
        status = "";
        animFrom("page", 0);
    }

    public void reveal(Module m) {
        for (Page p : Page.values()) if (p.category == m.category) go(p);
        expanded.add(m.id);
        highlight = reveal = m.id;
        highlightTime = 2.2f;
        fields.remove("search");
        focus = null;
    }

    public void scroll(float amount) {
        int i = page.ordinal();
        scroll[i] = Math.max(0, Math.min(maxScroll, scroll[i] - amount * 24));
    }

    @Override protected void submit(String id) {
        String v = field(id).toString().trim();
        if (id.equals("friend")) {
            if (nx.config.addFriend(v)) { field(id).setLength(0); status = ""; nx.changed(); }
            else status = "Enter a new 1-16 character Minecraft name";
        } else if (id.equals("profile")) {
            if (nx.config.create(v)) { field(id).setLength(0); status = "Created " + v; }
            else status = "Use a new name: letters, numbers, - or _";
        } else if (id.equals("search")) {
            List<Search.Result> r = Search.find(nx.modules, v, 1);
            if (!r.isEmpty()) reveal(r.get(0).module());
        }
    }

    public void render(Canvas canvas, float sw, float sh, float mouseX, float mouseY, float delta) {
        begin(canvas, mouseX, mouseY, delta);
        sampleFps();
        float open = anim("open", 1);
        c.rect(0, 0, sw, sh, Canvas.alpha(0xA0030408, open));

        float w = Math.min(sw - 16, 700), h = Math.min(sh - 16, 420);
        float x = (sw - w) / 2, y = (sh - h) / 2 + (1 - open) * 10;
        boolean compact = w < 520;
        float side = compact ? 38 : 126;

        c.shadow(x, y, w, h, 12, 0x000000, 1.6f);
        c.round(x, y, w, h, 12, surf[0]);
        sidebar(x, y, side, h, compact);
        c.rect(x + side, y + 8, c.px, h - 16, surf[4]);
        c.outline(x, y, w, h, 12, surf[4]);

        float cx = x + side + 10, cw = w - side - 20;
        float chipW = Math.min(150, cw * 0.36f);
        textField("search", cx, y + 10, cw - chipW - 8, t("Search modules and settings"), 20);
        Icons.search(c, cx + 7, y + 15.5f, MUTED);
        playerChip(cx + cw - chipW, y + 10, chipW);

        float top = y + 38, viewH = h - 46;
        float p = anim("page", 1);
        int i = page.ordinal();
        clip(cx - 2, top, cw + 4, viewH);
        float cy = top + 2 - scroll[i] + (1 - p) * 8;
        c.text(t(page.title), cx, cy, 14, TEXT);
        cy += 22;
        float end;
        switch (page) {
            case HOME: end = home(cx, cy, cw); break;
            case HUD: end = hudPage(cx, cy, cw); break;
            case SKIN: end = skinPage(cx, cy, cw); break;
            case FRIENDS: end = friendsPage(cx, cy, cw); break;
            case SETTINGS: end = settingsPage(cx, cy, cw); break;
            default: end = moduleGrid(nx.modules.in(page.category), cx, cy, cw, top);
        }
        float contentH = end - (top + 2 - scroll[i] + (1 - p) * 8) + 6;
        unclip();
        maxScroll = Math.max(0, contentH - viewH);
        scroll[i] = Math.min(scroll[i], maxScroll);
        if (maxScroll > 0) {
            float bar = Math.max(20, viewH * viewH / contentH);
            c.round(cx + cw + 4, top + (viewH - bar) * scroll[i] / maxScroll, 2, bar, 1, 0x44FFFFFF);
        }
        // Fade the incoming page in with a veil in the window colour.
        if (p < 1) c.rect(cx - 2, top, cw + 4, viewH, Canvas.alpha(surf[0], (1 - p) * 0.85f));
        highlightTime = Math.max(0, highlightTime - dt);
        searchResults(cx, y + 33, cw - chipW - 8);
    }

    private void sampleFps() {
        fpsTimer += dt;
        if (fpsTimer >= 0.5f) {
            fpsTimer = 0;
            System.arraycopy(fpsHistory, 1, fpsHistory, 0, fpsHistory.length - 1);
            fpsHistory[fpsHistory.length - 1] = nx.platform.fps();
            fpsCount = Math.min(fpsHistory.length, fpsCount + 1);
        }
    }

    private void sidebar(float x, float y, float w, float h, boolean compact) {
        c.round(x + 3, y + 3, w - 4, h - 6, 10, surf[1]);
        c.round(x + 11, y + 12, 16, 16, 5, accent);
        // The NEXORA mark: an "N" cut from the accent tile.
        c.line(x + 16, y + 24, x + 16, y + 16, 1.6f, 0xFF0B0C12);
        c.line(x + 16, y + 16, x + 22, y + 24, 1.6f, 0xFF0B0C12);
        c.line(x + 22, y + 24, x + 22, y + 16, 1.6f, 0xFF0B0C12);
        if (!compact) {
            c.text("NEXORA", x + 34, y + 12, 11, TEXT);
            c.text("SEE THE GAME DIFFERENTLY", x + 34, y + 24, 4.8f, MUTED);
        }
        Page[] pages = Page.values();
        float rowH = Math.min(24, (h - 74) / pages.length);
        float top = y + 38;
        float ind = anim("nav", page.ordinal());
        c.round(x + 7, top + ind * rowH + 1, w - 12, rowH - 2, 6, Canvas.alpha(accent, 0.18f));
        c.round(x + 7, top + ind * rowH + 5, 2, rowH - 10, 1, accent);
        for (Page p : pages) {
            float ry = top + p.ordinal() * rowH;
            boolean sel = p == page, hov = hover(x + 7, ry, w - 12, rowH);
            if (hov && !sel) c.round(x + 7, ry + 1, w - 12, rowH - 2, 6, 0x10FFFFFF);
            int col = sel ? TEXT : hov ? 0xFFC6CAD9 : MUTED;
            Icons.draw(c, p.ordinal(), x + 15, ry + rowH / 2 - 5, 10, sel ? accent : col);
            if (!compact) c.text(t(p.title), x + 33, ry + rowH / 2 - 4, 8.5f, col);
            hit(x + 7, ry, w - 12, rowH, () -> go(p));
        }
        boolean in = nx.platform.inWorld();
        c.round(x + 14, y + h - 22, 5, 5, 2.5f, in ? GOOD : FAINT);
        if (!compact) {
            c.text(c.fit(nx.platform.session(), 7.5f, w - 34), x + 24, y + h - 27, 7.5f, TEXT);
            c.text(t("Session") + " " + PlayStats.format(nx.config.stats.sessionSeconds()), x + 24, y + h - 16, 7, MUTED);
        }
    }

    private void avatar(String name, float x, float y, float s) {
        if (!c.head(name, x, y, s)) {
            c.round(x, y, s, s, s / 4, Canvas.alpha(accent, 0.35f));
            c.textCentered(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT), x + s / 2, y + s / 2 - s * 0.28f, s * 0.55f, TEXT);
        }
    }

    private void playerChip(float x, float y, float w) {
        c.round(x, y, w, 20, 6, surf[2]);
        avatar(nx.platform.username(), x + 4, y + 3, 14);
        c.text(c.fit(nx.platform.username(), 8, w - 28), x + 23, y + 6, 8, TEXT);
        hit(x, y, w, 20, () -> go(Page.SKIN));
    }

    private void searchResults(float x, float y, float w) {
        String q = field("search").toString();
        if (q.trim().isEmpty()) return;
        List<Search.Result> results = Search.find(nx.modules, q, 7);
        float h = Math.max(1, results.size()) * 24 + 8;
        c.shadow(x, y, w, h, 8, 0x000000, 1.2f);
        c.round(x, y, w, h, 8, surf[1] | 0xFF000000);
        c.outline(x, y, w, h, 8, surf[4]);
        block(x, y, w, h);
        if (results.isEmpty()) { c.text(t("No results"), x + 10, y + 12, 8, MUTED); return; }
        float ry = y + 4;
        for (Search.Result r : results) {
            if (hover(x + 4, ry, w - 8, 23)) c.round(x + 4, ry, w - 8, 23, 5, Canvas.alpha(accent, 0.18f));
            String title = r.setting() == null ? r.module().name : r.module().name + "  ›  " + r.setting().name;
            c.text(c.fit(title, 8, w - 80), x + 10, ry + 3, 8, TEXT);
            c.text(c.fit(r.module().description, 7, w - 80), x + 10, ry + 13, 7, MUTED);
            String cat = t(titleOf(r.module().category));
            c.text(cat, x + w - 10 - c.textWidth(cat, 7), ry + 8, 7, accent);
            hit(x + 4, ry, w - 8, 23, () -> reveal(r.module()));
            ry += 24;
        }
    }

    private static String titleOf(Category k) {
        for (Page p : Page.values()) if (p.category == k) return p.title;
        return k.name();
    }

    // ---------------------------------------------------------------- module pages

    private float moduleGrid(List<Module> list, float x, float y, float w, float viewTop) {
        int cols = w >= 330 ? 2 : 1;
        float gap = 8, cw = (w - gap * (cols - 1)) / cols;
        float[] ys = new float[cols];
        Arrays.fill(ys, y);
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            float mxp = x + col * (cw + gap), myp = ys[col];
            if (m.id.equals(reveal)) {
                int pi = page.ordinal();
                scroll[pi] = Math.max(0, scroll[pi] + myp - viewTop - 4);
                reveal = null;
            }
            ys[col] += moduleCard(m, mxp, myp, cw) + gap;
        }
        float end = y;
        for (float v : ys) end = Math.max(end, v);
        return end;
    }

    private float moduleCard(Module m, float x, float y, float w) {
        float t = anim("ex:" + m.id, expanded.contains(m.id) ? 1 : 0);
        float full = anim("h:" + m.id, measured.getOrDefault(m.id, 0f));
        float h = 38 + full * t;
        card(x, y, w, h);
        if (m.id.equals(highlight) && highlightTime > 0)
            c.outline(x - 1, y - 1, w + 2, h + 2, 9, Canvas.alpha(accent, Math.min(1, highlightTime)));
        if (m.enabled) c.round(x, y + 10, 2, 18, 1, accent);
        c.text(c.fit(m.name, 9.5f, w - 62), x + 10, y + 9, 9.5f, TEXT);
        c.text(c.fit(m.description, 7.2f, w - 62), x + 10, y + 23, 7.2f, MUTED);
        hit(x, y, w, 38, () -> { if (!expanded.remove(m.id)) expanded.add(m.id); });
        toggle(m.id, x + w - 48, y + 13, m.enabled, () -> m.enabled = !m.enabled);
        Icons.chevron(c, x + w - 13, y + 19, t, MUTED);
        if (t > 0.01f) {
            clip(x, y + 38, w, Math.max(0, h - 40));
            c.rect(x + 10, y + 38, w - 20, c.px, surf[4]);
            float sy = y + 44;
            for (Setting s : m.settings) if (s.isVisible()) sy += settingRow(m.id, s, x + 10, sy, w - 20) + 3;
            sy += settingRow(m.id, m.bind, x + 10, sy, w - 20) + 3;
            unclip();
            float target = sy - (y + 38) + 4;
            if (!measured.containsKey(m.id)) animFrom("h:" + m.id, target);
            measured.put(m.id, target);
        }
        return h;
    }
    private final Map<String, Float> measured = new HashMap<>();

    private float hudPage(float x, float y, float w) {
        button(x, y, buttonWidth(t("Edit HUD")), t("Edit HUD"), true, openEditor);
        return moduleGrid(nx.modules.in(Category.HUD), x, y + 26, w, y - 22);
    }

    // ---------------------------------------------------------------- home

    private float home(float x, float y, float w) {
        float gap = 8;
        int cols = w >= 420 ? 3 : w >= 290 ? 2 : 1;
        float cw = (w - gap * (cols - 1)) / cols, ch = 98;
        float[][] at = new float[6][];
        for (int i = 0; i < 6; i++) at[i] = new float[]{x + (i % cols) * (cw + gap), y + (i / cols) * (ch + gap)};
        playerCard(at[0][0], at[0][1], cw, ch);
        fpsCard(at[1][0], at[1][1], cw, ch);
        moduleCountCard(at[2][0], at[2][1], cw, ch);
        profileCard(at[3][0], at[3][1], cw, ch);
        friendsCard(at[4][0], at[4][1], cw, ch);
        hudCard(at[5][0], at[5][1], cw, ch);
        return activeList(x, y + ((6 + cols - 1) / cols) * (ch + gap), w);
    }

    private void stat(String k, String v, float x, float y, float w) {
        c.text(k, x, y, 7.5f, MUTED);
        c.text(v, x + w - c.textWidth(v, 7.5f), y, 7.5f, TEXT);
    }

    private void playerCard(float x, float y, float w, float h) {
        card(x, y, w, h);
        avatar(nx.platform.username(), x + 10, y + 10, 28);
        c.text(c.fit(nx.platform.username(), 10, w - 54), x + 46, y + 15, 10, TEXT);
        c.text(t("Player"), x + 46, y + 28, 7, accent);
        PlayStats s = nx.config.stats;
        stat(t("Session"), PlayStats.format(s.sessionSeconds()), x + 10, y + 48, w - 20);
        stat(t("Today"), PlayStats.format(s.todaySeconds()), x + 10, y + 63, w - 20);
        stat(t("Streak"), s.streak() + " " + t(s.streak() == 1 ? "day" : "days"), x + 10, y + 78, w - 20);
    }

    private void fpsCard(float x, float y, float w, float h) {
        card(x, y, w, h);
        c.text("FPS", x + 10, y + 10, 8, MUTED);
        c.text(Integer.toString(nx.platform.fps()), x + 10, y + 22, 20, TEXT);
        float gx = x + 10, gy = y + 50, gw = w - 20, gh = 38;
        float lo = Float.MAX_VALUE, hi = 0;
        for (int i = fpsHistory.length - fpsCount; i < fpsHistory.length; i++) {
            lo = Math.min(lo, fpsHistory[i]);
            hi = Math.max(hi, fpsHistory[i]);
        }
        // Zoom to the visible range, but keep at least 20 FPS of span so small jitter stays small.
        float mid = (lo + hi) / 2, span = Math.max(20, (hi - lo) * 1.25f), base = mid - span / 2;
        for (int i = fpsHistory.length - fpsCount + 1; i < fpsHistory.length; i++) {
            float x1 = gx + gw * (i - 1) / (fpsHistory.length - 1), x2 = gx + gw * i / (fpsHistory.length - 1);
            c.line(x1, gy + gh - gh * (fpsHistory[i - 1] - base) / span, x2, gy + gh - gh * (fpsHistory[i] - base) / span, 1.2f, accent);
        }
        c.rect(gx, gy + gh + 2, gw, c.px, surf[4]);
    }

    private void moduleCountCard(float x, float y, float w, float h) {
        card(x, y, w, h);
        c.text(t("Modules"), x + 10, y + 10, 8, MUTED);
        int total = nx.modules.all().size();
        long on = nx.modules.enabledCount();
        float frac = anim("ring", (float) on / total);
        float cx = x + w - 42, cy = y + h / 2 + 4;
        for (int i = 0; i < 90; i++) {
            double a = -Math.PI / 2 + i / 90.0 * Math.PI * 2;
            c.round(cx + (float) Math.cos(a) * 26 - 2, cy + (float) Math.sin(a) * 26 - 2, 4, 4, 2, i < frac * 90 ? accent : surf[3]);
        }
        c.textCentered(Math.round(frac * 100) + "%", cx, cy - 4, 9, TEXT);
        c.text(Long.toString(on), x + 10, y + 30, 22, TEXT);
        c.text(t("Active") + " / " + total, x + 10, y + 58, 7.5f, MUTED);
    }

    private void profileCard(float x, float y, float w, float h) {
        card(x, y, w, h);
        c.text(t("Configuration"), x + 10, y + 10, 8, MUTED);
        c.text(c.fit(nx.config.profile(), 13, w - 20), x + 10, y + 28, 13, TEXT);
        c.round(x + 10, y + 52, 5, 5, 2.5f, GOOD);
        c.text(t("Auto-save on"), x + 20, y + 51, 7.5f, MUTED);
        button(x + 10, y + h - 28, w - 20, t("Manage profiles"), false, () -> go(Page.SETTINGS));
    }

    private void friendsCard(float x, float y, float w, float h) {
        card(x, y, w, h);
        c.text(t("Friends"), x + 10, y + 10, 8, MUTED);
        List<String> f = nx.config.friends;
        if (f.isEmpty()) c.text(t("No friends added"), x + 10, y + 36, 7.5f, FAINT);
        int fit = Math.max(1, (int) ((w - 16) / 26));
        for (int i = 0; i < Math.min(fit, f.size()); i++) {
            float ax = x + 10 + i * 26;
            avatar(f.get(i), ax, y + 28, 20);
            c.round(ax + 15, y + 43, 7, 7, 3.5f, surf[2] | 0xFF000000);
            c.round(ax + 16, y + 44, 5, 5, 2.5f, nx.platform.isOnline(f.get(i)) ? GOOD : FAINT);
        }
        button(x + 10, y + h - 28, w - 20, t("View friends"), false, () -> go(Page.FRIENDS));
    }

    private void hudCard(float x, float y, float w, float h) {
        card(x, y, w, h);
        float px = x + 10, py = y + 10, pw = w - 20, ph = 50;
        c.round(px, py, pw, ph, 5, 0xFF07080C);
        clip(px, py, pw, ph);
        preview.miniature(c, px, py, pw, ph, accent);
        unclip();
        long on = nx.modules.hud().stream().filter(e -> e.enabled).count();
        c.text(on + " " + t("elements enabled"), x + 10, y + 63, 7, MUTED);
        button(x + 10, y + h - 26, w - 20, t("Customize"), false, openEditor);
    }

    private float activeList(float x, float y, float w) {
        List<Module> on = nx.modules.all().stream().filter(m -> m.enabled).collect(java.util.stream.Collectors.toList());
        float h = 28 + Math.max(1, on.size()) * 22;
        card(x, y, w, h);
        c.text(t("Active modules"), x + 10, y + 10, 8.5f, TEXT);
        float ry = y + 26;
        if (on.isEmpty()) c.text(t("No modules enabled"), x + 10, ry + 4, 7.5f, FAINT);
        for (Module m : on) {
            c.round(x + 10, ry + 7, 4, 4, 2, accent);
            c.text(m.name, x + 20, ry + 5, 8, TEXT);
            c.text(t(titleOf(m.category)), x + w * 0.45f, ry + 5, 7.5f, MUTED);
            button(x + w - 90, ry + 1, 50, t("Settings"), false, () -> reveal(m));
            toggle("home:" + m.id, x + w - 32, ry + 4, m.enabled, () -> m.enabled = !m.enabled);
            ry += 22;
        }
        return y + h;
    }

    // ---------------------------------------------------------------- skin, friends, settings

    private float skinPage(float x, float y, float w) {
        float pw = Math.min(170, w * 0.42f), ph = 250;
        card(x, y, pw, ph);
        float pixel = 6.4f;
        c.skin(x + pw / 2 - 8 * pixel, y + (ph - 32 * pixel) / 2, pixel, skinLayer);
        float rx = x + pw + 8, rw = w - pw - 8;
        card(rx, y, rw, 108);
        c.text(c.fit(nx.platform.username(), 12, rw - 20), rx + 10, y + 12, 12, TEXT);
        c.text(c.fit(nx.platform.session(), 7.5f, rw - 20), rx + 10, y + 30, 7.5f, MUTED);
        c.text(t("Outer skin layer"), rx + 10, y + 54, 8, MUTED);
        toggle("skinLayer", rx + rw - 32, y + 52, skinLayer, () -> skinLayer = !skinLayer);
        button(rx + 10, y + 78, Math.min(120, rw - 20), t("Copy username"), false, () -> { nx.platform.copy(nx.platform.username()); status = "Copied"; });
        c.text(status, rx + 10, y + 116, 7.5f, GOOD);
        return y + ph;
    }

    private float friendsPage(float x, float y, float w) {
        float bw = Math.max(50, buttonWidth(t("Add")));
        textField("friend", x, y, w - bw - 6, t("Player name"), 8);
        button(x + w - bw, y + 1, bw, t("Add"), true, () -> submit("friend"));
        c.text(status, x, y + 25, 7.5f, 0xFFFF8A95);
        float ry = y + 38;
        for (String f : new ArrayList<>(nx.config.friends)) {
            card(x, ry, w, 34);
            avatar(f, x + 7, ry + 7, 20);
            boolean on = nx.platform.isOnline(f);
            c.text(f, x + 35, ry + 7, 9, TEXT);
            c.round(x + 35, ry + 22, 4, 4, 2, on ? GOOD : FAINT);
            c.text(t(on ? "On this server" : "Not on this server"), x + 43, ry + 20, 7, MUTED);
            float rb = Math.max(52, buttonWidth(t("Remove")));
            button(x + w - rb - 8, ry + 8, rb, t("Remove"), false, () -> { nx.config.friends.remove(f); nx.changed(); });
            ry += 40;
        }
        if (nx.config.friends.isEmpty()) c.text(t("No friends added"), x, ry + 4, 8, FAINT);
        return ry + 10;
    }

    private float section(String title, List<Setting> list, float x, float y, float w) {
        float h = measured.getOrDefault("sec:" + title, 60f);
        card(x, y, w, h);
        c.text(t(title), x + 10, y + 10, 9.5f, TEXT);
        float sy = y + 28;
        for (Setting s : list) sy += settingRow("pref", s, x + 10, sy, w - 20) + 4;
        measured.put("sec:" + title, sy - y + 4);
        return y + sy - y + 12;
    }

    private float settingsPage(float x, float y, float w) {
        int cols = w >= 380 ? 2 : 1;
        float cw = cols == 2 ? (w - 8) / 2 : w;
        Preferences p = nx.prefs;
        List<Setting> look = new ArrayList<>(Arrays.asList(p.language, p.accent, p.theme, p.uiScale));
        if (nx.platform.supportsBlur()) look.add(p.blur);
        float left = section("Appearance", look, x, y, cw);
        left = section("Sound", Arrays.asList(p.sounds, p.volume), x, left, cw);
        float rx = cols == 2 ? x + cw + 8 : x;
        float right = section("Controls", Arrays.asList(p.guiKey, p.editorKey), rx, cols == 2 ? y : left, cw);
        right = configSection(rx, right, cw);
        // Every module keybind in one place.
        float h = 28 + nx.modules.all().size() * 22;
        card(rx, right, cw, h);
        c.text(t("Module keybinds"), rx + 10, right + 10, 9.5f, TEXT);
        float by = right + 26;
        for (Module m : nx.modules.all()) {
            c.text(m.name, rx + 10, by + 5, 8, MUTED);
            float bw = 60;
            String label = capturing == m.bind ? "..." : Keys.name(m.bind.key);
            c.round(rx + cw - bw - 10, by + 1, bw, 16, 5, surf[3]);
            if (capturing == m.bind) c.outline(rx + cw - bw - 10, by + 1, bw, 16, 5, accent);
            c.textCentered(label, rx + cw - bw / 2 - 10, by + 5, 8, TEXT);
            hit(rx + cw - bw - 10, by + 1, bw, 16, () -> capturing = m.bind);
            by += 22;
        }
        if (capturing != null) c.text(t("Press a key (Esc clears)"), x, y - 12, 7.5f, accent);
        return Math.max(left, right + h);
    }

    private float configSection(float x, float y, float w) {
        List<String> profiles = nx.config.profiles();
        float h = 118 + profiles.size() * 22;
        card(x, y, w, h);
        c.text(t("Configuration"), x + 10, y + 10, 9.5f, TEXT);
        float third = (w - 28) / 3;
        button(x + 10, y + 26, third, t("Save"), true, () -> { nx.config.save(); status = "Saved " + nx.config.profile(); });
        button(x + 14 + third, y + 26, third, t("Reload"), false, () -> { nx.config.reload(); status = "Reloaded from disk"; });
        boolean sure = confirm.equals("reset");
        button(x + 18 + 2 * third, y + 26, third, t(sure ? "Confirm?" : "Reset all"), false, () -> {
            if (sure) { nx.config.resetSettings(); confirm = ""; status = "Settings reset"; } else confirm = "reset";
        });
        float ry = y + 50;
        for (String name : profiles) {
            boolean active = name.equals(nx.config.profile());
            c.round(x + 10, ry, w - 20, 19, 5, active ? Canvas.alpha(accent, 0.18f) : surf[3]);
            c.text(c.fit(name, 8, w - 130), x + 18, ry + 6, 8, TEXT);
            if (active) c.text(t("Active"), x + w - 18 - c.textWidth(t("Active"), 7.5f), ry + 6, 7.5f, accent);
            else {
                button(x + w - 108, ry + 0.5f, 46, t("Load"), false, () -> { nx.config.switchTo(name); status = "Loaded " + name; });
                boolean del = confirm.equals("del:" + name);
                button(x + w - 58, ry + 0.5f, 46, del ? "OK?" : t("Delete"), false, () -> {
                    if (del) { nx.config.delete(name); confirm = ""; } else confirm = "del:" + name;
                });
            }
            ry += 22;
        }
        float cb = 52;
        textField("profile", x + 10, ry + 4, w - cb - 26, t("New profile name"), 8);
        button(x + w - cb - 10, ry + 5, cb, t("Create"), false, () -> submit("profile"));
        c.text(c.fit(status, 7.5f, w - 20), x + 10, ry + 32, 7.5f, GOOD);
        return y + h + 8;
    }
}
