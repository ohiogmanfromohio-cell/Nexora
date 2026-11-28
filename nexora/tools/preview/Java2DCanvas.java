import dev.nexora.core.Platform;
import dev.nexora.core.gui.Canvas;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

/** Desktop stand-in for Minecraft drawing. Used only by previews and tests. */
public class Java2DCanvas extends Canvas {
    public record Label(String text, float x, float y) { }
    public final BufferedImage image;
    public final java.util.List<Label> labels = new ArrayList<>();
    private final Graphics2D g;
    private final Deque<Shape> clips = new ArrayDeque<>();
    private final Font font;

    public Java2DCanvas(int w, int h, float scale) throws Exception {
        image = new BufferedImage((int) (w * scale), (int) (h * scale), BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
        g.scale(scale, scale);
        px = 1 / scale;
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        font = Font.createFont(Font.TRUETYPE_FONT, new java.io.File("platforms/fabric-1.21.11/src/main/resources/assets/nexora/font/inter.otf"));
    }
    private void color(int c) { g.setColor(new Color(c, true)); }
    public void rect(float x, float y, float w, float h, int c) {
        if (w <= 0 || h <= 0 || (c >>> 24) == 0) return;
        // Same edge snapping as the Minecraft canvas: shared edges always round to the same pixel.
        float x1 = Math.round(x / px) * px, y1 = Math.round(y / px) * px;
        float x2 = Math.round((x + w) / px) * px, y2 = Math.round((y + h) / px) * px;
        color(c); g.fill(new Rectangle2D.Float(x1, y1, x2 - x1, y2 - y1));
    }
    private Font at(float size) { return font.deriveFont(size * 1.02f); }
    public void text(String s, float x, float y, float size, int c) {
        labels.add(new Label(s, x, y));
        color(c); g.setFont(at(size)); g.drawString(s, x, y + size * 0.87f);
    }
    public float textWidth(String s, float size) { return (float) at(size).getStringBounds(s, g.getFontRenderContext()).getWidth(); }
    public void pushClip(float x, float y, float w, float h) { clips.push(g.getClip() == null ? new Rectangle(-9999, -9999, 99999, 99999) : g.getClip()); g.clip(new Rectangle2D.Float(x, y, w, h)); }
    public void popClip() { g.setClip(clips.pop()); }
    public boolean head(String n, float x, float y, float s) { return false; }
    public void skin(float x, float y, float p, boolean layer) {
        // Neutral mannequin: the real skin texture only exists inside Minecraft.
        int[] parts = {4,0,8,8, 4,8,8,12, 0,8,4,12, 12,8,4,12, 4,20,4,12, 8,20,4,12};
        for (int i = 0; i < parts.length; i += 4)
            rect(x + parts[i] * p, y + parts[i+1] * p, parts[i+2] * p - 1, parts[i+3] * p - 1, i == 0 ? 0xFF50586E : 0xFF393F52);
    }
}
