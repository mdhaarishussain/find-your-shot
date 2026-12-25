package com.mdhaarishussain.findyourshot.core.edit;

import java.util.List;

/** Draws brush strokes into a small grey picture that says how much of a spot's change each part of the photo gets. */
public final class Masks {
    public static final int SIDE = 768;
    private Masks() {}

    /** Width and height of a mask for a photo of this shape. */
    public static int[] size(int w, int h) { double s = SIDE / (double) Math.max(w, h); return new int[] {Math.max(1, (int) Math.round(w * s)), Math.max(1, (int) Math.round(h * s))}; }

    /** @param start what the strokes are drawn on, or null for nothing @param soft 0 for a hard brush, 1 for a soft one */
    public static byte[] strokes(List<Spot.Stroke> strokes, int w, int h, float soft, byte[] start) {
        byte[] m = start == null ? new byte[w * h] : start.clone(); for (Spot.Stroke s : strokes) stroke(s, w, h, soft, m); return m;
    }

    /** Draws one more stroke on top. Only the part of the mask that it touches is worked on, so that the paint keeps up with the finger. */
    public static void stroke(Spot.Stroke s, int w, int h, float soft, byte[] m) {
        int n = s.path.size() / 2; if (n == 0) return;
        float r = Math.max(1, s.r * Math.max(w, h)), hard = 1 - .95f * soft; float[] p = new float[n * 2]; float l = w, t = h, right = 0, low = 0;
        for (int k = 0; k < n; k++) { p[k * 2] = s.path.get(k * 2) * w; p[k * 2 + 1] = s.path.get(k * 2 + 1) * h; l = Math.min(l, p[k * 2]); right = Math.max(right, p[k * 2]); t = Math.min(t, p[k * 2 + 1]); low = Math.max(low, p[k * 2 + 1]); }
        int bx = (int) Math.max(0, l - r - 1), by = (int) Math.max(0, t - r - 1), bw = (int) Math.min(w, right + r + 2) - bx, bh = (int) Math.min(h, low + r + 2) - by; if (bw <= 0 || bh <= 0) return;
        // The nearest distance to the path first, so that going over the same place twice in one stroke doesn't pile up.
        float[] near = new float[bw * bh]; java.util.Arrays.fill(near, r * r);
        for (int k = 0; k < Math.max(1, n - 1); k++) {
            float ax = p[k * 2], ay = p[k * 2 + 1], ex = k + 1 < n ? p[k * 2 + 2] : ax, ey = k + 1 < n ? p[k * 2 + 3] : ay, dx = ex - ax, dy = ey - ay, d = dx * dx + dy * dy, one = d < 1e-6f ? 0 : 1 / d;
            int x0 = (int) Math.max(bx, Math.min(ax, ex) - r), x1 = (int) Math.min(bx + bw - 1, Math.max(ax, ex) + r + 1), y0 = (int) Math.max(by, Math.min(ay, ey) - r), y1 = (int) Math.min(by + bh - 1, Math.max(ay, ey) + r + 1);
            for (int y = y0; y <= y1; y++) { float py = y + .5f - ay; int row = (y - by) * bw - bx; for (int x = x0; x <= x1; x++) { float px = x + .5f - ax, u = Math.max(0, Math.min(1, (px * dx + py * dy) * one)), fx = px - u * dx, fy = py - u * dy, q = fx * fx + fy * fy; if (q < near[row + x]) near[row + x] = q; } }
        }
        for (int y = 0; y < bh; y++) for (int x = 0; x < bw; x++) {
            float q = near[y * bw + x]; if (q >= r * r) continue;
            float v = 1 - Develop.smooth(hard, 1, (float) Math.sqrt(q) / r); int i = (by + y) * w + bx + x; float was = (m[i] & 255) / 255f; m[i] = (byte) Math.round((s.erase ? was * (1 - v) : was + (1 - was) * v) * 255);
        }
    }
}
