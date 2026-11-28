package dev.nexora.core.fx;

/**
 * Receives world-space quads. Coordinates are relative to the player's eyes. Implementations draw
 * with the depth test on, so terrain hides whatever is behind it.
 */
public interface WorldSink {
    /** Flat colour. */
    int COLOR = 0;
    /** Textured with the game's own rain or snow image. */
    int RAIN = 1, SNOW = 2;

    void begin(int layer);
    void vertex(float x, float y, float z, float u, float v, int argb);
    void end();
}
