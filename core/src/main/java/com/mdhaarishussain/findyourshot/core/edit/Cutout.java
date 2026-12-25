package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Box;
import com.mdhaarishussain.findyourshot.core.Rgb;

/**
 * Finds the outline of a person or a thing inside the box that the object finder drew around it, without another model. The colours inside and
 * around the box are learned as two small groups of clouds, every pixel gets a chance of belonging to either, and that chance spreads to its
 * neighbours but not across edges (random walks with priors, Grady). The result is refined along the photo's own edges.
 */
public final class Cutout {
    private static final int SIDE = 176, CLOUDS = 5;
    private Cutout() {}

    /** @param box where the thing is, as shares of the photo @return one byte a pixel, w x h, 255 for the thing */
    public static byte[] mask(Rgb photo, Box box, int w, int h) {
        Rgb s = photo.fit(SIDE); int sw = s.w, sh = s.h; double mx = Math.max(3.0 / sw, box.w() * .12), my = Math.max(3.0 / sh, box.h() * .10);
        int x0 = at(box.x0 - mx, sw), y0 = at(box.y0 - my, sh), x1 = Math.min(sw, Math.max(x0 + 2, at(box.x1 + mx, sw))), y1 = Math.min(sh, Math.max(y0 + 2, at(box.y1 + my, sh))), n = sw * sh; float[] lab = new float[n * 3], p = new float[n], t = new float[3];
        for (int i = 0; i < n; i++) { Colour.toLab(Colour.toLinear((s.px[i * 3] & 255) / 255f), Colour.toLinear((s.px[i * 3 + 1] & 255) / 255f), Colour.toLinear((s.px[i * 3 + 2] & 255) / 255f), t); lab[i * 3] = t[0]; lab[i * 3 + 1] = t[1] * 2.2f; lab[i * 3 + 2] = t[2] * 2.2f; }

        // Where it can be at all, and how likely before looking at colours: surely not outside the box, most likely in its middle.
        float[] prior = new float[n]; float[] in = new float[n], out = new float[n]; double reach = 1.1 * Math.max(box.w(), box.h());
        for (int y = 0; y < sh; y++) for (int x = 0; x < sw; x++) {
            int i = y * sw + x; double u = ((x + .5) / sw - box.cx()) / box.w() * 2, v = ((y + .5) / sh - box.cy()) / box.h() * 2, r = Math.pow(Math.pow(Math.abs(u), 2.4) + Math.pow(Math.abs(v), 2.4), 1 / 2.4);
            boolean may = x >= x0 && x < x1 && y >= y0 && y < y1; prior[i] = may ? (float) (.88 / (1 + Math.exp((r - .93) * 7))) : 0; p[i] = r < .8 ? 1 : 0;
            in[i] = r < .72 ? 1 : 0; out[i] = !may && Math.abs((x + .5) / sw - box.cx()) < box.w() / 2 + reach && Math.abs((y + .5) / sh - box.cy()) < box.h() / 2 + reach ? 1 : r > 1.12 ? 1 : 0;
        }
        float[] right = new float[n], down = new float[n], slant = new float[n], back = new float[n]; edges(lab, sw, sh, right, down, slant, back);
        for (int round = 0; round < 5; round++) {
            if (round > 0) for (int i = 0; i < n; i++) { in[i] = p[i] > .6f ? p[i] : 0; out[i] = p[i] < .4f && out[i] >= 0 ? near(i % sw, i / sw, sw, sh, box, reach) * (1 - p[i]) : 0; }
            double[][] a = clouds(lab, in, n), b = clouds(lab, out, n); if (a == null || b == null) break;
            float[] want = new float[n], hold = new float[n];
            for (int i = 0; i < n; i++) {
                if (prior[i] <= 0) { want[i] = 0; hold[i] = 9; continue; }
                double f = chance(a, lab, i) * prior[i], g = chance(b, lab, i) * (1 - prior[i]), c = f + g < 1e-9 ? prior[i] : f / (f + g); want[i] = (float) c; hold[i] = .035f + .11f * (float) Math.abs(2 * c - 1);
            }
            spread(p, want, hold, right, down, slant, back, sw, sh, x0, y0, x1, y1);
        }
        for (int i = 0; i < n; i++) p[i] = Develop.smooth(.36f, .64f, p[i]);
        islands(p, sw, sh);

        // Up to the size that is asked for, along the edges of the photo itself.
        Rgb big = photo.fit(Math.max(w, h)); int bw = big.w, bh = big.h; float[] light = new float[bw * bh], rough = new float[bw * bh], o = new float[bw * bh * 4];
        for (int y = 0; y < bh; y++) for (int x = 0; x < bw; x++) { int i = y * bw + x; light[i] = Colour.light(Colour.luma(Colour.toLinear((big.px[i * 3] & 255) / 255f), Colour.toLinear((big.px[i * 3 + 1] & 255) / 255f), Colour.toLinear((big.px[i * 3 + 2] & 255) / 255f))); rough[i] = between(p, sw, sh, (x + .5) / bw, (y + .5) / bh); }
        int r = Math.max(2, Math.round(Math.max(bw, bh) / (float) SIDE * 1.6f)); Maps.guided(light, rough, bw, bh, r, 3e-4f, o, 0); for (int i = 0; i < rough.length; i++) rough[i] = Develop.smooth(.12f, .88f, o[i * 4] * light[i] + o[i * 4 + 1]);
        byte[] m = new byte[w * h]; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) m[y * w + x] = (byte) Math.round(255 * between(rough, bw, bh, (x + .5) / w, (y + .5) / h));
        return m;
    }

    private static int at(double v, int n) { return (int) Math.round(Math.max(0, Math.min(1, v)) * n); }
    private static float near(int x, int y, int w, int h, Box b, double reach) { return Math.abs((x + .5) / w - b.cx()) < b.w() / 2 + reach && Math.abs((y + .5) / h - b.cy()) < b.h() / 2 + reach ? 1 : 0; }

    /** How easily belonging passes between neighbours: freely over even ground, hardly over an edge. */
    private static void edges(float[] c, int w, int h, float[] right, float[] down, float[] slant, float[] back) {
        double s = 0; int k = 0; for (int y = 0; y < h; y++) for (int x = 0; x + 1 < w; x++) { s += apart(c, y * w + x, y * w + x + 1); k++; } for (int y = 0; y + 1 < h; y++) for (int x = 0; x < w; x++) { s += apart(c, y * w + x, y * w + w + x); k++; }
        double b = 1 / Math.max(1e-6, 1.6 * s / Math.max(1, k));
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x; if (x + 1 < w) right[i] = pass(c, i, i + 1, b, 1); if (y + 1 < h) down[i] = pass(c, i, i + w, b, 1);
            if (x + 1 < w && y + 1 < h) slant[i] = pass(c, i, i + w + 1, b, .7); if (x > 0 && y + 1 < h) back[i] = pass(c, i, i + w - 1, b, .7);
        }
    }
    private static float pass(float[] c, int i, int j, double b, double k) { return (float) (k * (.004 + Math.exp(-b * apart(c, i, j)))); }
    private static double apart(float[] c, int i, int j) { double a = c[i * 3] - c[j * 3], b = c[i * 3 + 1] - c[j * 3 + 1], d = c[i * 3 + 2] - c[j * 3 + 2]; return a * a + b * b + d * d; }

    /** Settles every pixel between what its colour says and what its neighbours are (successive over-relaxation). */
    private static void spread(float[] p, float[] want, float[] hold, float[] right, float[] down, float[] slant, float[] back, int w, int h, int x0, int y0, int x1, int y1) {
        for (int i = 0; i < p.length; i++) if (want[i] == 0 && hold[i] > 5) p[i] = 0;
        for (int pass = 0; pass < 90; pass++) for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
            int i = y * w + x; float s = want[i] * hold[i], k = hold[i], v;
            if (x + 1 < w) { v = right[i]; s += v * p[i + 1]; k += v; } if (x > 0) { v = right[i - 1]; s += v * p[i - 1]; k += v; }
            if (y + 1 < h) { v = down[i]; s += v * p[i + w]; k += v; if (x + 1 < w) { v = slant[i]; s += v * p[i + w + 1]; k += v; } if (x > 0) { v = back[i]; s += v * p[i + w - 1]; k += v; } }
            if (y > 0) { v = down[i - w]; s += v * p[i - w]; k += v; if (x > 0) { v = slant[i - w - 1]; s += v * p[i - w - 1]; k += v; } if (x + 1 < w) { v = back[i - w + 1]; s += v * p[i - w + 1]; k += v; } }
            p[i] += 1.6f * (s / k - p[i]); if (p[i] < 0) p[i] = 0; else if (p[i] > 1) p[i] = 1;
        }
    }

    /** Groups weighted colours into a few clouds. Each is 13 numbers: weight and height, middle, and how it is stretched. */
    private static double[][] clouds(float[] c, float[] weight, int n) {
        double all = 0; for (float f : weight) all += f; if (all < 12) return null;
        double[][] m = new double[CLOUDS][3]; int first = -1; for (int i = 0; i < n && first < 0; i++) if (weight[i] > .5f) first = i; if (first < 0) return null;
        for (int k = 0; k < 3; k++) { double s = 0; for (int i = 0; i < n; i++) s += weight[i] * c[i * 3 + k]; m[0][k] = s / all; }
        for (int j = 1; j < CLOUDS; j++) { double most = -1; int best = first; for (int i = 0; i < n; i++) if (weight[i] > .5f) { double d = 9; for (int q = 0; q < j; q++) d = Math.min(d, apart(c, i, m[q])); if (d > most) { most = d; best = i; } } for (int k = 0; k < 3; k++) m[j][k] = c[best * 3 + k]; }
        int[] mine = new int[n];
        for (int round = 0; round < 9; round++) {
            double[][] s = new double[CLOUDS][4];
            for (int i = 0; i < n; i++) if (weight[i] > 0) { int b = 0; double d = 1e9; for (int j = 0; j < CLOUDS; j++) { double e = apart(c, i, m[j]); if (e < d) { d = e; b = j; } } mine[i] = b; for (int k = 0; k < 3; k++) s[b][k] += weight[i] * c[i * 3 + k]; s[b][3] += weight[i]; }
            for (int j = 0; j < CLOUDS; j++) if (s[j][3] > 0) for (int k = 0; k < 3; k++) m[j][k] = s[j][k] / s[j][3];
        }
        double[][] o = new double[CLOUDS][13]; double[][] v = new double[CLOUDS][7];
        for (int i = 0; i < n; i++) if (weight[i] > 0) { int j = mine[i]; double a = c[i * 3] - m[j][0], b = c[i * 3 + 1] - m[j][1], d = c[i * 3 + 2] - m[j][2], q = weight[i]; v[j][0] += q; v[j][1] += q * a * a; v[j][2] += q * a * b; v[j][3] += q * a * d; v[j][4] += q * b * b; v[j][5] += q * b * d; v[j][6] += q * d * d; }
        for (int j = 0; j < CLOUDS; j++) {
            if (v[j][0] < 1e-6) continue;
            double k = 1 / v[j][0], e = 6e-4; double[] q = {v[j][1] * k + e, v[j][2] * k, v[j][3] * k, v[j][2] * k, v[j][4] * k + e, v[j][5] * k, v[j][3] * k, v[j][5] * k, v[j][6] * k + e}, z = Colour.inverse(q);
            double det = q[0] * (q[4] * q[8] - q[5] * q[7]) - q[1] * (q[3] * q[8] - q[5] * q[6]) + q[2] * (q[3] * q[7] - q[4] * q[6]); o[j][0] = v[j][0] / all / Math.sqrt(Math.max(1e-18, det)); System.arraycopy(m[j], 0, o[j], 1, 3); System.arraycopy(z, 0, o[j], 4, 9);
        }
        return o;
    }
    private static double apart(float[] c, int i, double[] m) { double a = c[i * 3] - m[0], b = c[i * 3 + 1] - m[1], d = c[i * 3 + 2] - m[2]; return a * a + b * b + d * d; }

    private static double chance(double[][] g, float[] c, int i) {
        double s = 1e-7; for (double[] k : g) { if (k[0] == 0) continue; double a = c[i * 3] - k[1], b = c[i * 3 + 1] - k[2], d = c[i * 3 + 2] - k[3], q = a * (k[4] * a + k[5] * b + k[6] * d) + b * (k[7] * a + k[8] * b + k[9] * d) + d * (k[10] * a + k[11] * b + k[12] * d); if (q < 60) s += k[0] * Math.exp(-q / 2); }
        return s;
    }

    /** Drops bits that hang on to nothing. */
    private static void islands(float[] p, int w, int h) {
        int n = w * h; int[] of = new int[n], stack = new int[n]; java.util.ArrayList<int[]> size = new java.util.ArrayList<>(); size.add(new int[1]);
        for (int i = 0; i < n; i++) if (p[i] > .5f && of[i] == 0) {
            int id = size.size(), k = 0, c = 0; stack[k++] = i; of[i] = id;
            while (k > 0) { int j = stack[--k], x = j % w, y = j / w; c++; for (int d = 0; d < 4; d++) { int a = x + (d == 0 ? 1 : d == 1 ? -1 : 0), b = y + (d == 2 ? 1 : d == 3 ? -1 : 0); if (a < 0 || b < 0 || a >= w || b >= h) continue; int q = b * w + a; if (p[q] > .5f && of[q] == 0) { of[q] = id; stack[k++] = q; } } }
            size.add(new int[] {c});
        }
        int most = 0; for (int[] s : size) most = Math.max(most, s[0]);
        for (int i = 0; i < n; i++) if (of[i] > 0 && size.get(of[i])[0] < most * .08) p[i] = 0;
    }

    private static float between(float[] v, int w, int h, double x, double y) {
        double px = Math.max(0, Math.min(w - 1, x * w - .5)), py = Math.max(0, Math.min(h - 1, y * h - .5)); int a = (int) px, b = (int) py, c = Math.min(w - 1, a + 1), d = Math.min(h - 1, b + 1); float fx = (float) (px - a), fy = (float) (py - b);
        return (v[b * w + a] * (1 - fx) + v[b * w + c] * fx) * (1 - fy) + (v[d * w + a] * (1 - fx) + v[d * w + c] * fx) * fy;
    }
}
