package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Rgb;

/**
 * What the tools need to know about the surroundings of a pixel, worked out once on a small copy of the photo. Each map holds two numbers a and b,
 * and a * light + b gives the brightness of the surroundings without smearing over edges (guided filter, He, Sun and Tang), so that brighter
 * shadows get no glowing rims. The preview and the saved photo read the same maps, which is why they match.
 */
public final class Maps {
    public static final int SIDE = 512;
    public final int w, h;
    /** Wide surroundings (a, b), then middling ones (a, b). */
    public final float[] wide;
    /** Close surroundings (a, b), then how much of the light comes through the haze (a, b). */
    public final float[] close;
    /** The colour of the haze, as real light. */
    public final float[] air;
    /** Brightness of the small copy, as eyes see it. */
    public final float[] light;

    public Maps(Rgb photo) {
        Rgb s = photo.fit(SIDE); w = s.w; h = s.h; int n = w * h; light = new float[n]; float[] table = new float[256], dark = new float[n]; float[][] c = new float[3][n];
        for (int i = 0; i < 256; i++) table[i] = Colour.toLinear(i / 255f);
        for (int i = 0; i < n; i++) { for (int k = 0; k < 3; k++) c[k][i] = table[s.px[i * 3 + k] & 255]; light[i] = Colour.light(Colour.luma(c[0][i], c[1][i], c[2][i])); }
        double u = Math.max(w, h) / 512.0; wide = new float[n * 4]; close = new float[n * 4];
        guided(light, light, w, h, r(24, u), .008f, wide, 0); guided(light, light, w, h, r(11, u), .02f, wide, 2); guided(light, light, w, h, r(2, u), .004f, close, 0);
        // Haze: somewhere near every clear pixel at least one colour is nearly black. Where nothing is, something pale lies in front of it (dark channel, He, Sun and Tang).
        for (int i = 0; i < n; i++) dark[i] = Math.min(c[0][i], Math.min(c[1][i], c[2][i]));
        float[] low = least(dark, w, h, r(7, u)); air = air(low, c, n);
        for (int i = 0; i < n; i++) dark[i] = Math.min(c[0][i] / air[0], Math.min(c[1][i] / air[1], c[2][i] / air[2]));
        low = least(dark, w, h, r(7, u)); for (int i = 0; i < n; i++) low[i] = 1 - .95f * Math.min(1, low[i]);
        guided(light, low, w, h, r(20, u), .001f, close, 2);
    }

    private static int r(double at512, double u) { return Math.max(1, (int) Math.round(at512 * u)); }

    /** The haze's colour: the average of the photo's haziest thousandth, but never quite white and never dark. */
    private static float[] air(float[] low, float[][] c, int n) {
        int[] count = new int[256]; for (float v : low) count[Math.min(255, (int) (v * 255))]++;
        int cut = 255, seen = 0; while (cut > 0 && seen + count[cut] < Math.max(16, n / 1000)) seen += count[cut--];
        double[] s = new double[3]; int k = 0;
        for (int i = 0; i < n; i++) if ((int) (low[i] * 255) >= cut) { for (int j = 0; j < 3; j++) s[j] += c[j][i]; k++; }
        float[] a = new float[3]; for (int j = 0; j < 3; j++) a[j] = (float) Math.max(.35, Math.min(.92, s[j] / Math.max(1, k)));
        return a;
    }

    /** Fits "what = a * guide + b" around every pixel and writes a and b into o at offset at, four numbers a pixel. */
    static void guided(float[] guide, float[] what, int w, int h, int r, float eps, float[] o, int at) {
        int n = w * h; float[] gg = new float[n], gp = new float[n];
        for (int i = 0; i < n; i++) { gg[i] = guide[i] * guide[i]; gp[i] = guide[i] * what[i]; }
        float[] mg = box(guide, w, h, r), mp = what == guide ? mg : box(what, w, h, r), mgg = box(gg, w, h, r), mgp = what == guide ? mgg : box(gp, w, h, r), a = new float[n], b = new float[n];
        for (int i = 0; i < n; i++) { a[i] = (mgp[i] - mg[i] * mp[i]) / (Math.max(0, mgg[i] - mg[i] * mg[i]) + eps); b[i] = mp[i] - a[i] * mg[i]; }
        a = box(a, w, h, r); b = box(b, w, h, r);
        for (int i = 0; i < n; i++) { o[i * 4 + at] = a[i]; o[i * 4 + at + 1] = b[i]; }
    }

    /** Average over a square of 2r + 1 pixels, smaller at the rims. */
    static float[] box(float[] v, int w, int h, int r) {
        float[] t = new float[w * h], o = new float[w * h];
        for (int y = 0; y < h; y++) {
            double s = 0; int k = 0, row = y * w; for (int x = 0; x < Math.min(r, w); x++) { s += v[row + x]; k++; }
            for (int x = 0; x < w; x++) { if (x + r < w) { s += v[row + x + r]; k++; } if (x - r - 1 >= 0) { s -= v[row + x - r - 1]; k--; } t[row + x] = (float) (s / k); }
        }
        double[] s = new double[w]; int k = 0;
        for (int y = 0; y < Math.min(r, h); y++) { for (int x = 0; x < w; x++) s[x] += t[y * w + x]; k++; }
        for (int y = 0; y < h; y++) {
            if (y + r < h) { for (int x = 0; x < w; x++) s[x] += t[(y + r) * w + x]; k++; }
            if (y - r - 1 >= 0) { for (int x = 0; x < w; x++) s[x] -= t[(y - r - 1) * w + x]; k--; }
            for (int x = 0; x < w; x++) o[y * w + x] = (float) (s[x] / k);
        }
        return o;
    }

    private static float[] least(float[] v, int w, int h, int r) {
        float[] t = new float[w * h], o = new float[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { float m = 9; for (int i = Math.max(0, x - r); i <= Math.min(w - 1, x + r); i++) m = Math.min(m, v[y * w + i]); t[y * w + x] = m; }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { float m = 9; for (int i = Math.max(0, y - r); i <= Math.min(h - 1, y + r); i++) m = Math.min(m, t[i * w + x]); o[y * w + x] = m; }
        return o;
    }

    /** Reads four numbers between the pixels, the way the graphics chip does. */
    static void read(float[] m, int w, int h, double x, double y, float[] o) {
        double px = Math.max(0, Math.min(w - 1, x * w - .5)), py = Math.max(0, Math.min(h - 1, y * h - .5)); int a = (int) px, b = (int) py, c = Math.min(w - 1, a + 1), d = Math.min(h - 1, b + 1); float fx = (float) (px - a), fy = (float) (py - b);
        for (int k = 0; k < 4; k++) o[k] = (m[(b * w + a) * 4 + k] * (1 - fx) + m[(b * w + c) * 4 + k] * fx) * (1 - fy) + (m[(d * w + a) * 4 + k] * (1 - fx) + m[(d * w + c) * 4 + k] * fx) * fy;
    }
}
