package dev.nexora.core.fx;

/** What the world renderer needs to know each frame. Filled in by the platform layer. */
public abstract class WorldView {
    /** Eye position, interpolated for this frame. */
    public double x, y, z;
    public double feetY;
    public boolean onGround;
    public long timeOfDay, ticks;
    public float partial;
    public int renderChunks = 8;
    /** Brightness around the player, 0..1. */
    public float ambient = 1;

    /** Y just above the highest block that stops rain in this column. */
    public abstract int rainHeight(int blockX, int blockZ);
}
