package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Rgb;

/**
 * The light that spills over from lamps, the sun and shining edges, the way it does in a soft lens or in film, and in streaks when the light was moving.
 * It is worked out once on a small copy of the photo. The screen and the saved photo read the same small picture, which is why they match.
 */
public final class Bloom {
    public static final int SIDE = 512;
    public final int w, h;
    /** Four numbers a pixel, real light: red, green and blue that is spilled there, and 0. */
    public final float[] light;
    /** What it was made with. */
    public final Kind kind;

    /** Everything that changes the small picture. How strong the glow is and its colour only matter later, so those sliders cost nothing. */
    public static final class Kind {
        final float range, reach, streaks, dx, dy;
        /** @param warp how the photo is turned and cut, because streaks run at an angle to the finished photo, or null */
        public Kind(Edit e, Warp warp) {
            range = e.get(Dial.GLOW_RANGE) / 100; reach = e.get(Dial.GLOW_REACH) / 100; streaks = e.get(Dial.STREAKS) / 100;
            double a = Math.toRadians(e.get(Dial.STREAK_ANGLE)), x = Math.cos(a), y = -Math.sin(a);
            if (warp != null) { double k = .02 * Math.min(warp.outW(), warp.outH()); double[] p = warp.source(.5, .5), q = warp.source(.5 + k * x / warp.outW(), .5 + k * y / warp.outH()); x = (q[0] - p[0]) * warp.w; y = (q[1] - p[1]) * warp.h; }
            double n = Math.max(1e-9, Math.hypot(x, y)); dx = streaks == 0 ? 1 : (float) (x / n); dy = streaks == 0 ? 0 : (float) (y / n);
        }
        @Override public boolean equals(Object o) { if (!(o instanceof Kind)) return false; Kind k = (Kind) o; return k.range == range && k.reach == reach && k.streaks == streaks && Math.abs(k.dx - dx) < 1e-4 && Math.abs(k.dy - dy) < 1e-4; }
        @Override public int hashCode() { return java.util.Objects.hash(range, reach, streaks); }
    }

    /** Whether an edit needs one at all. */
    public static boolean wanted(Edit e) { if (e.get(Dial.GLOW) > 0) return true; for (Spot s : e.spots) if (s.by[Spot.Does.GLOW.ordinal()] > 0) return true; return false; }

    public Bloom(Rgb photo, Kind k) {
        kind = k; Rgb s = photo.fit(SIDE); w = s.w; h = s.h; int n = w * h; float[][] c = new float[3][n]; float[] table = new float[256];
        for (int i = 0; i < 256; i++) table[i] = Colour.toLinear(i / 255f);
        // Only what is bright spills over. A lamp is much brighter than the white that a file can hold, so what is nearly white counts for more.
        float lo = k.range > 0 ? .68f - .33f * k.range : .68f - .22f * k.range, hi = lo + .26f; int side = Math.max(w, h);
        for (int i = 0; i < n; i++) { float r = table[s.px[i * 3] & 255], g = table[s.px[i * 3 + 1] & 255], b = table[s.px[i * 3 + 2] & 255], v = Colour.light(Math.max(r, Math.max(g, b)) * .5f + Colour.luma(r, g, b) * .5f), t = Develop.smooth(lo, hi, v) * (1 + 2.5f * Develop.smooth(.86f, 1, v)); float m = Math.max(1e-6f, Math.max(r, Math.max(g, b))); c[0][i] = pure(r, m) * t; c[1][i] = pure(g, m) * t; c[2][i] = pure(b, m) * t; }
        // A lamp glows, but a whole white sky would drown the photo in milk, so the more of it is bright, the less each part spills.
        double full = 0; for (int i = 0; i < n; i++) full += Math.min(1, Math.max(c[0][i], Math.max(c[1][i], c[2][i]))); float less = (float) (1 / (1 + 5 * full / n));
        light = new float[n * 4]; double far = .009 * Math.pow(3, k.reach) * side;
        for (int q = 0; q < 3; q++) {
            float[] v = c[q]; for (int i = 0; i < n; i++) v[i] *= less;
            if (k.streaks < 1) {        // close around the light, and three times further and further out, each on a smaller picture because it is softer
                float m = 1 - k.streaks; float[] a = v; int aw = w, ah = h; double r = far * .7;
                for (int step = 0; step < 4; step++) {
                    float[] o = soft(a, aw, ah, r / (1 << step)); float g = m * NEAR[step]; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) light[(y * w + x) * 4 + q] += g * (step == 0 ? o[y * w + x] : at(o, aw, ah, (x + .5) / w, (y + .5) / h));
                    if (step < 3) { a = small(a, aw, ah); aw = b(aw); ah = b(ah); r *= 2.3; }
                }
            }
            if (k.streaks > 0) { for (int i = 0; i < n; i++) v[i] *= Math.min(1, v[i] / less); float[] a = streaks(v, w, h, k.dx, k.dy, far * 9); for (int i = 0; i < n; i++) light[i * 4 + q] += k.streaks * 2.2f * a[i]; }
        }
        // The heart of a lamp is plain white in a photo and only its rim shows a colour. The glow gets that colour back.
        for (int i = 0; i < n * 4; i += 4) { float y = Colour.luma(light[i], light[i + 1], light[i + 2]); for (int q = 0; q < 3; q++) light[i + q] = Math.max(0, y + 1.4f * (light[i + q] - y)); }
    }

    /** A lamp is brighter than a photo can show, which pales its colour. This takes it back to where it came from. */
    private static float pure(float v, float most) { return most * (float) Math.pow(v / most, 1.9); }

    private static final float[] NEAR = {.40f, .55f, .70f, .85f};

    private static int b(int n) { return Math.max(1, (n + 1) / 2); }
    /** Three averages after each other are round enough for the eye. @param r half their width in pixels */
    private static float[] soft(float[] v, int w, int h, double r) { int k = Math.max(1, (int) Math.round(r)); return Maps.box(Maps.box(Maps.box(v, w, h, k), w, h, k), w, h, k); }

    private static float[] small(float[] v, int w, int h) {
        int nw = b(w), nh = b(h); float[] o = new float[nw * nh];
        for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) { int a = Math.min(w - 1, x * 2), b = Math.min(w - 1, a + 1), c = Math.min(h - 1, y * 2), d = Math.min(h - 1, c + 1); o[y * nw + x] = (v[c * w + a] + v[c * w + b] + v[d * w + a] + v[d * w + b]) / 4; }
        return o;
    }

    /** Between the pixels, as the graphics chip reads a picture. */
    private static float at(float[] v, int w, int h, double x, double y) {
        double px = Math.max(0, Math.min(w - 1, x * w - .5)), py = Math.max(0, Math.min(h - 1, y * h - .5)); int a = (int) px, b = (int) py, c = Math.min(w - 1, a + 1), d = Math.min(h - 1, b + 1); float fx = (float) (px - a), fy = (float) (py - b);
        return (v[b * w + a] * (1 - fx) + v[b * w + c] * fx) * (1 - fy) + (v[d * w + a] * (1 - fx) + v[d * w + c] * fx) * fy;
    }

    /** Draws every light out along one direction, fading as it goes. The picture is turned so that the streaks lie flat, which makes them equally thin whichever way they run. */
    private static float[] streaks(float[] v, int w, int h, float dx, float dy, double far) {
        int tw = (int) Math.ceil(Math.abs(w * dx) + Math.abs(h * dy)) + 2, th = (int) Math.ceil(Math.abs(w * dy) + Math.abs(h * dx)) + 2; float[] t = new float[tw * th], o = new float[w * h]; float keep = (float) Math.exp(-1 / Math.max(1, far)), rest = (1 - keep) / 2;
        for (int y = 0; y < th; y++) {
            int row = y * tw; double v0 = y + .5 - th / 2.0;
            for (int x = 0; x < tw; x++) { double u = x + .5 - tw / 2.0, sx = u * dx - v0 * dy + w / 2.0, sy = u * dy + v0 * dx + h / 2.0; if (sx > -.5 && sy > -.5 && sx < w + .5 && sy < h + .5) t[row + x] = at(v, w, h, sx / w, sy / h); }
            float[] back = new float[tw]; float s = 0; for (int x = tw - 1; x >= 0; x--) { s = s * keep + t[row + x]; back[x] = s; }
            s = 0; for (int x = 0; x < tw; x++) { float here = t[row + x]; s = s * keep + here; t[row + x] = rest * (s + back[x] - here); }
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { double px = x + .5 - w / 2.0, py = y + .5 - h / 2.0, u = px * dx + py * dy, q = -px * dy + py * dx; o[y * w + x] = at(t, tw, th, (u + tw / 2.0) / tw, (q + th / 2.0) / th); }
        return o;
    }

    /** What is spilled at a place in the photo as it was taken, read as smoothly as the graphics chip does it (a cubic spline), because the small picture is much coarser than the photo. */
    void at(double x, double y, float[] o) {
        double px = x * w - .5, py = y * h - .5; int i = (int) Math.floor(px), j = (int) Math.floor(py); float fx = (float) (px - i), fy = (float) (py - j); float[] a = weights(fx), b = weights(fy); o[0] = o[1] = o[2] = 0;
        for (int m = 0; m < 4; m++) for (int n = 0; n < 4; n++) { int k = (Math.max(0, Math.min(h - 1, j - 1 + m)) * w + Math.max(0, Math.min(w - 1, i - 1 + n))) * 4; float v = a[n] * b[m]; for (int q = 0; q < 3; q++) o[q] += v * light[k + q]; }
    }
    private static float[] weights(float f) { float g = 1 - f; return new float[] {g * g * g / 6, (4 - 6 * f * f + 3 * f * f * f) / 6, (4 - 6 * g * g + 3 * g * g * g) / 6, f * f * f / 6}; }

    /** The colour that the glow is multiplied with. At rest it is a touch warm, as on film, where red light spreads furthest. Its brightness stays about the same. */
    static float[] tint(float warmth) {
        warmth = warmth * .9f + .1f;
        float[] c = warmth >= 0 ? new float[] {1, 1 - .62f * warmth, 1 - .9f * warmth} : new float[] {1 + .7f * warmth, 1 + .28f * warmth, 1}; float y = Colour.luma(c[0], c[1], c[2]), k = (float) Math.pow(y, -.8); for (int i = 0; i < 3; i++) c[i] *= k; return c;
    }
}
