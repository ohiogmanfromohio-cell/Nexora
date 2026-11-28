package dev.nexora.core.fx;

/** Collects four corners and emits them wound so the front faces the viewer at the origin. */
final class Quads {
    private final float[] p = new float[20];
    private final int[] color = new int[4];
    private int n;
    WorldSink out;
    /** Quads emitted since the last reset. */
    int count;

    void corner(double x, double y, double z, double u, double v, int argb) {
        int o = n * 5;
        p[o] = (float) x; p[o + 1] = (float) y; p[o + 2] = (float) z; p[o + 3] = (float) u; p[o + 4] = (float) v;
        color[n] = argb;
        if (++n == 4) flush();
    }

    void corner(double x, double y, double z, int argb) { corner(x, y, z, 0, 0, argb); }

    private void flush() {
        n = 0;
        if (((color[0] | color[1] | color[2] | color[3]) >>> 24) == 0) return;
        // Cross product of the diagonals; works for triangles written as quads too.
        float ax = p[10] - p[0], ay = p[11] - p[1], az = p[12] - p[2];
        float bx = p[15] - p[5], by = p[16] - p[6], bz = p[17] - p[7];
        float dot = (ay * bz - az * by) * (p[0] + p[10]) + (az * bx - ax * bz) * (p[1] + p[11])
                + (ax * by - ay * bx) * (p[2] + p[12]);
        count++;
        if (dot > 0) for (int i = 3; i >= 0; i--) emit(i);
        else for (int i = 0; i < 4; i++) emit(i);
    }

    private void emit(int i) {
        int o = i * 5;
        out.vertex(p[o], p[o + 1], p[o + 2], p[o + 3], p[o + 4], color[i]);
    }
}
