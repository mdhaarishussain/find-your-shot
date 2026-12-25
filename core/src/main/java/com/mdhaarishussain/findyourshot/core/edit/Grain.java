package com.mdhaarishussain.findyourshot.core.edit;

import java.util.Random;

/** A square of film-like grain that can be laid edge to edge. The same one every time, so that a saved photo has the grain that was seen. */
public final class Grain {
    public static final int SIDE = 256;
    private Grain() {}

    /** One byte a pixel, 128 for no change. */
    public static byte[] tile() {
        int n = SIDE; Random r = new Random(17); float[] v = new float[n * n], t = new float[n * n]; for (int i = 0; i < v.length; i++) v[i] = (float) r.nextGaussian();
        float[] k = {.06f, .24f, .4f, .24f, .06f};
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) for (int j = -2; j <= 2; j++) t[y * n + x] += k[j + 2] * v[y * n + (x + j + n) % n];
        java.util.Arrays.fill(v, 0); for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) for (int j = -2; j <= 2; j++) v[y * n + x] += k[j + 2] * t[(y + j + n) % n * n + x];
        double s = 0; for (float f : v) s += f * f; s = Math.sqrt(s / v.length); byte[] o = new byte[n * n];
        for (int i = 0; i < o.length; i++) o[i] = (byte) Math.max(0, Math.min(255, Math.round(128 + v[i] / s * 40)));
        return o;
    }
}
