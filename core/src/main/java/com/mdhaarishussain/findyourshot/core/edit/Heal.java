package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Rgb;
import java.util.List;

/** Covers a small blemish with picture from close by and bends its light and colour until the rim fits. Nothing is invented: every pixel comes from the same photo. */
public final class Heal {
    private static final int RIM = 48;
    /** How much more than the blemish itself is read around it, so that the rim can be compared. */
    public static final float WIDE = 1.12f;
    private Heal() {}

    /**
     * Looks for the place nearby whose surroundings fit best. @param r radius as a share of the longer side @param not places that must not be copied, because they are blemishes too
     * @param skip how many of the best places to pass over, for another try @return x and y, 0 to 1
     */
    public static float[] find(Rgb s, float x, float y, float r, List<Repair> not, int skip) {
        double big = Math.max(s.w, s.h), rad = Math.max(1.5, r * big), cx = x * s.w, cy = y * s.h; List<double[]> all = new java.util.ArrayList<>(); float[] a = new float[3], b = new float[3];
        for (double far : new double[] {2.15, 2.7, 3.4, 4.4, 5.8}) for (int k = 0; k < 28; k++) {
            double t = (k + (far > 3 ? .5 : 0)) * Math.PI / 14, dx = Math.cos(t) * far * rad, dy = Math.sin(t) * far * rad, e = rad * 1.35; if (cx + dx < e || cy + dy < e || cx + dx > s.w - e || cy + dy > s.h - e) continue;
            boolean clash = false; for (Repair q : not) if (Math.hypot(cx + dx - q.x * s.w, cy + dy - q.y * s.h) < rad * 1.1 + q.r * big) clash = true; if (clash) continue;
            // The rim: colour may differ evenly, since that is corrected, but the pattern should be the same. The inside should be as calm as the rim.
            double[] m = new double[3], v = new double[3]; int n = 0; double calmA = 0, calmB = 0; float[] lastA = new float[3], lastB = new float[3];
            for (double ring : new double[] {1.08, 1.3}) for (int i = 0; i < 32; i++, n++) {
                double u = i * Math.PI / 16, px = Math.cos(u) * rad * ring, py = Math.sin(u) * rad * ring; read(s, cx + px, cy + py, a); read(s, cx + dx + px, cy + dy + py, b);
                for (int c = 0; c < 3; c++) { double d = a[c] - b[c]; m[c] += d; v[c] += d * d; if (i > 0) { calmA += Math.abs(a[c] - lastA[c]); calmB += Math.abs(b[c] - lastB[c]); } lastA[c] = a[c]; lastB[c] = b[c]; }
            }
            double cost = 0; for (int c = 0; c < 3; c++) { double mean = m[c] / n; cost += v[c] / n - mean * mean + .35 * mean * mean; }
            double in = 0, two = 0; int q = 0; for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) if (i * i + j * j < 6) { read(s, cx + dx + i * rad * .38, cy + dy + j * rad * .38, b); double l = b[0] * .3 + b[1] * .6 + b[2] * .1; in += l; two += l * l; q++; }
            double rough = Math.sqrt(Math.max(0, two / q - in / q * in / q)), calm = calmA / (n * 3) * 1.2 + 3; if (rough > calm * 2) cost += (rough - calm * 2) * (rough - calm * 2) * .5;
            all.add(new double[] {cost * (1 + far * .04) + Math.abs(calmA - calmB) / n, (cx + dx) / s.w, (cy + dy) / s.h});
        }
        if (all.isEmpty()) return null;
        all.sort((p, q) -> Double.compare(p[0], q[0])); double[] f = all.get(0);
        // Another try means another place, not the pixel next to the last one.
        List<double[]> kept = new java.util.ArrayList<>(); for (double[] p : all) { boolean same = false; for (double[] q : kept) same |= Math.hypot((p[1] - q[1]) * s.w, (p[2] - q[2]) * s.h) < rad * 1.2; if (!same) kept.add(p); if (kept.size() > skip % 8) break; }
        f = kept.get(Math.min(kept.size() - 1, skip % 8)); return new float[] {(float) f[1], (float) f[2]};
    }

    private static void read(Rgb s, double x, double y, float[] o) {
        int a = Math.max(0, Math.min(s.w - 1, (int) x)), b = Math.max(0, Math.min(s.h - 1, (int) y)); for (int k = 0; k < 3; k++) { int t = 0, n = 0; for (int j = Math.max(0, b - 1); j <= Math.min(s.h - 1, b + 1); j++) for (int i = Math.max(0, a - 1); i <= Math.min(s.w - 1, a + 1); i++) { t += s.px[(j * s.w + i) * 3 + k] & 255; n++; } o[k] = t / (float) n; }
    }

    /**
     * Makes the patch. @param at pixels around the blemish, red, green and blue packed the way Android does, side x side, with the blemish in the middle
     * @param from the same number of pixels around the place it is copied from @param r radius in pixels @return the patch, side x side, clear outside the circle and soft at its rim
     */
    public static int[] patch(int[] at, int[] from, int side, float r) {
        float mid = (side - 1) / 2f; float[] bx = new float[RIM], by = new float[RIM]; float[][] d = new float[3][RIM]; int blur = Math.max(1, Math.round(r / 14));
        for (int i = 0; i < RIM; i++) { double t = i * 2 * Math.PI / RIM; bx[i] = (float) (Math.cos(t) * r * 1.02); by[i] = (float) (Math.sin(t) * r * 1.02); for (int k = 0; k < 3; k++) d[k][i] = mean(at, side, mid + bx[i], mid + by[i], blur, k) - mean(from, side, mid + bx[i], mid + by[i], blur, k); }
        // The difference at the rim, carried smoothly to the inside. Worked out on a coarse grid, since it has no detail.
        int g = 24; float[][] fix = new float[3][(g + 1) * (g + 1)];
        for (int y = 0; y <= g; y++) for (int x = 0; x <= g; x++) {
            float px = (x / (float) g * 2 - 1) * r * 1.05f, py = (y / (float) g * 2 - 1) * r * 1.05f; double all = 0; double[] s = new double[3];
            for (int i = 0; i < RIM; i++) { double q = (px - bx[i]) * (px - bx[i]) + (py - by[i]) * (py - by[i]) + r * r * .002, v = 1 / (q * Math.sqrt(q)); all += v; for (int k = 0; k < 3; k++) s[k] += v * d[k][i]; }
            for (int k = 0; k < 3; k++) fix[k][y * (g + 1) + x] = (float) (s[k] / all);
        }
        int[] o = new int[side * side];
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
            float dx = x - mid, dy = y - mid, q = (float) Math.sqrt(dx * dx + dy * dy) / r; if (q >= 1) continue;
            float gx = Math.min(g - .001f, (dx / (r * 1.05f) + 1) / 2 * g), gy = Math.min(g - .001f, (dy / (r * 1.05f) + 1) / 2 * g); int i = (int) gx, j = (int) gy; float fx = gx - i, fy = gy - j; int c = from[y * side + x], v = Math.round(255 * (1 - Develop.smooth(.78f, 1, q))) << 24;
            for (int k = 0; k < 3; k++) { float[] f = fix[k]; int w = g + 1; float e = (f[j * w + i] * (1 - fx) + f[j * w + i + 1] * fx) * (1 - fy) + (f[j * w + w + i] * (1 - fx) + f[j * w + w + i + 1] * fx) * fy; v |= Math.max(0, Math.min(255, Math.round((c >> 16 - 8 * k & 255) + e))) << 16 - 8 * k; }
            o[y * side + x] = v;
        }
        return o;
    }

    private static float mean(int[] p, int side, float x, float y, int r, int k) { float s = 0; int n = 0; for (int j = Math.round(y) - r; j <= Math.round(y) + r; j++) for (int i = Math.round(x) - r; i <= Math.round(x) + r; i++) if (i >= 0 && j >= 0 && i < side && j < side) { s += p[j * side + i] >> 16 - 8 * k & 255; n++; } return n == 0 ? 0 : s / n; }
}
