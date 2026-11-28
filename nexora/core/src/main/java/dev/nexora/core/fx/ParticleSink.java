package dev.nexora.core.fx;

public interface ParticleSink {
    /** Spawns one client-only coloured particle. */
    void dust(double x, double y, double z, double vx, double vy, double vz, int rgb, float size);
}
