package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Rgb;

/**
 * The colour work for one pixel, written out plainly. The app draws with the same steps in app/src/main/assets/shaders/develop.frag; this copy
 * is what the tests check, what builds the looks, and what the app tries its suggestions with on a small copy. Change both together.
 */
public final class Develop {
    private final Plan p; private final Maps m;
    private final float[] a = new float[4], b = new float[4], lab = new float[3], t = new float[4], pick = new float[3];

    public Develop(Plan p, Maps m) { this.p = p; this.m = m; }

    static float smooth(float lo, float hi, float v) { float t = Math.max(0, Math.min(1, (v - lo) / (hi - lo))); return t * t * (3 - 2 * t); }

    /** How much more light the shadows slider gives surroundings of this brightness, in stops. */
    static float lift(float base, float s) { return s * 2.1f * (1 - smooth(0, .62f, base)) * (s > 0 ? 1 : .75f); }

    /** The same for highlights. Pure white hardly moves, or a blown sky would turn into flat grey. */
    static float tame(float base, float h) { return h * 1.15f * smooth(.42f, .82f, base) * (h > 0 ? 1 : 1 - .75f * smooth(.86f, 1, base)); }

    /** Lets light above white fade into white instead of cutting it off. Below the knee nothing changes. */
    static float shoulder(float v, float peak) {
        float k = .72f / (1 + .4f * (peak - 1));
        if (peak <= 1.0001f || v <= k) return v;
        float s = (peak - k) / (1 - k), u = Math.min(1, (v - k) / (peak - k)); return k + (1 - k) * s * u / (1 + (s - 1) * u);
    }

    /**
     * @param c real light, red, green, blue; replaced by the finished colour as it goes into a file
     * @param sx place in the photo as it was taken, 0 to 1 @param ox place in the finished photo
     * @param near brightness of the direct neighbours, blurred @param mask how much each drawn spot covers this pixel, or null
     */
    public void pixel(float[] c, double sx, double sy, double ox, double oy, float near, float low, float high, float[] mask) {
        float light = Colour.light(Colour.luma(c[0], c[1], c[2])), wide = light, mid = light, close = light, clear = 1;
        if (m != null) { Maps.read(m.wide, m.w, m.h, sx, sy, a); Maps.read(m.close, m.w, m.h, sx, sy, b); wide = a[0] * light + a[1]; mid = a[2] * light + a[3]; close = b[0] * light + b[1]; clear = Math.max(.1f, Math.min(1, b[2] * light + b[3])); }

        // The spots add up
        float stops = 0, contrast = 0, hi = p.highlights, sh = p.shadows, colour = 0, clarity = p.clarity, glow = p.glow, haze = p.haze, r = 1, g = 1, bl = 1, up = 1;
        if (p.spots > 0) Colour.toLab(c[0], c[1], c[2], pick);
        for (int i = 0; i < p.spots; i++) {
            float k = covers(i, (float) sx, (float) sy, mask == null ? 0 : mask[i]); int j = i * 4;
            stops += k * p.by1[j]; contrast += k * p.by1[j + 1]; hi += k * p.by1[j + 2]; sh += k * p.by1[j + 3]; colour += k * p.by2[j]; clarity += k * p.by2[j + 1]; glow += k * p.by2[j + 2]; haze += k * p.by2[j + 3];
            r *= 1 + k * (p.more[j] - 1); g *= 1 + k * (p.more[j + 1] - 1); bl *= 1 + k * (p.more[j + 2] - 1);
        }

        hi = Math.max(-1.25f, hi); sh = Math.min(1.9f, sh); haze = Math.max(-1, Math.min(1, haze));                      // more than that would put bright and dark in the wrong order

        // Detail, as a change of brightness against the surroundings
        float d = clarity * .9f * (light - mid) * (1 - smooth(.75f, 1, light)) + p.texture * 1.4f * (near - close), rough = high - low;
        if (clarity <= 0 && p.texture <= 0) d = light > mid ? Math.max(d, mid - light) : Math.min(d, mid - light);       // smoothing ends where the surroundings are, or a dark speck would turn into a light one
        if (p.sharpen > 0) { float w = smooth(.006f, .03f, rough), s = light + p.sharpen * 1.8f * w * (light - near), over = .012f + .25f * rough; d += Math.max(low - over, Math.min(high + over, s)) - light; }
        if (d != 0) {   // Multiplied, which keeps the colour. What is nearly black gets the rest as grey, since six times nothing is still nothing.
            float was = (float) Math.pow(light, 2.4), is = (float) Math.pow(Math.max(light + d, light * .3f), 2.4), k = Math.min(6, is / Math.max(was, 1e-7f)), rest = Math.max(0, is - was * k);
            for (int i = 0; i < 3; i++) c[i] = c[i] * k + rest;
        }

        // Haze
        if (haze != 0) {
            float w = (float) Math.pow(Math.max(0, wide), 2.4), ya = Colour.luma(p.air[0], p.air[1], p.air[2]), k, w2;
            if (haze > 0) { k = Math.max(.18f, 1 - haze * .9f * (1 - clear)); for (int i = 0; i < 3; i++) c[i] = Math.max(0, (c[i] - p.air[i] * (1 - k)) / k); w2 = Math.max(0, (w - ya * (1 - k)) / k); }
            else { k = -haze * (.25f + .6f * (1 - clear)); for (int i = 0; i < 3; i++) c[i] += ((p.air[i] * .4f + ya * .6f) * .85f - c[i]) * k; w2 = w + (ya * .85f - w) * k; }
            wide = Colour.light(w2);
        }

        // Light
        float x = c[0], y = c[1], z = c[2]; float[] q = p.white;
        c[0] = Math.max(0, q[0] * x + q[1] * y + q[2] * z) * r; c[1] = Math.max(0, q[3] * x + q[4] * y + q[5] * z) * g; c[2] = Math.max(0, q[6] * x + q[7] * y + q[8] * z) * bl;
        float rim = rim((float) ox, (float) oy, p.vignette), e = p.exposure + stops, base = (float) (wide * Math.pow(2, e / 2.4)), all = e + rim + lift(base, sh) + tame(base, hi);
        up = p.peak * Math.max(r, Math.max(g, bl)) * (float) Math.pow(2, Math.max(0, e + rim + Math.max(0, tame(1, hi)))); float times = (float) Math.pow(2, all), top = 0;
        for (int i = 0; i < 3; i++) { c[i] *= times; top = Math.max(top, c[i]); }
        if (up > 1.0001f && top > 0) { float s = shoulder(top, up) / top; for (int i = 0; i < 3; i++) c[i] = .5f * c[i] * s + .5f * shoulder(c[i], up); }

        // Glow: light on top of light, which never gets past white
        if (p.bloom != null && glow > 0) { p.bloom.at(sx, sy, t); q = p.spill; for (int i = 0; i < 3; i++) lab[i] = 1 - (float) Math.exp(-Math.min(2, glow) * Math.max(0, q[i * 3] * t[0] + q[i * 3 + 1] * t[1] + q[i * 3 + 2] * t[2])); for (int i = 0; i < 3; i++) c[i] += lab[i] * Math.max(0, 1 - c[i]); }

        // Tone, as the numbers stand in a file. The strongest and weakest of the three follow the curve and the third keeps its place between them, which keeps the hue.
        for (int i = 0; i < 3; i++) c[i] = Colour.toFile(Math.max(0, Math.min(1, c[i])));
        if (contrast != 0) { float s = Math.max(-1, Math.min(1, contrast)); tone(c, (float) Plan.contrast(max(c), s), (float) Plan.contrast(min(c), s)); }
        tone(c, tones(max(c), 3), tones(min(c), 3));
        for (int i = 0; i < 3; i++) c[i] = Colour.toLinear(tones(c[i], i));

        // Colour
        Colour.toLab(c[0], c[1], c[2], lab); float C = (float) Math.hypot(lab[1], lab[2]);
        if (C > 1e-5f) {
            float hue = (float) Math.atan2(lab[2], lab[1]), w = smooth(.012f, .06f, C); hues(hue, t);
            float skin = (float) Math.exp(-square((float) Math.toDegrees(hue) - 52) / (2 * 20 * 20)), v = p.vibrance > 0 ? p.vibrance * .9f * smooth(.004f, .045f, C) * (1 - smooth(.06f, .26f, C)) * (1 - .75f * skin) : p.vibrance * .75f * (1 - .5f * smooth(.05f, .25f, C));
            float times2 = Math.max(0, (1 + v) * (1 + p.saturation) * (1 + Math.max(-1, colour)) * (1 + w * (t[1] - 1))), to = hue + w * t[0]; lab[0] *= 1 + t[2] * Math.min(1, C / .16f);
            C *= times2; lab[1] = (float) (C * Math.cos(to)); lab[2] = (float) (C * Math.sin(to));
        }
        float L = Math.max(0, Math.min(1, lab[0])), wl = 1 - smooth(0, p.gradeLow, L), wh = smooth(p.gradeHigh, 1, L), wm = Math.max(0, 1 - wl - wh);
        for (int i = 0; i < 2; i++) lab[1 + i] += wl * p.grade[i] + wm * p.grade[4 + i] + wh * p.grade[8 + i];
        lab[0] = Math.max(0, lab[0] + wl * p.grade[2] + wm * p.grade[6] + wh * p.grade[10]);
        Colour.fromLab(lab[0], lab[1], lab[2], c); Colour.fit(c); for (int i = 0; i < 3; i++) c[i] = Colour.toFile(c[i]);

        if (p.look != null) { p.look.at(c[0], c[1], c[2], t); for (int i = 0; i < 3; i++) c[i] += p.lookStrength * (t[i] - c[i]); }
    }

    /** Darker (or brighter) towards the corners of the finished photo, in stops. */
    static float rim(float x, float y, float v) { float r = (float) Math.hypot(x * 2 - 1, y * 2 - 1) / 1.41421f; return v * (v < 0 ? 2.2f : 1.3f) * smooth(.28f, 1.05f, r); }

    /** How much of a spot's change this pixel gets, 0 to 1. */
    float covers(int i, float x, float y, float drawn) {
        int j = i * 4; float ax = Math.min(1, aspect()), ay = Math.min(1, 1 / aspect()), dx = (x - p.place[j]) * ax, dy = (y - p.place[j + 1]) * ay, k; int kind = Math.round(p.bend[j + 3]);
        if (kind == 3) k = drawn;
        else if (kind == 2) k = 1 - smooth(0, 1, dx * p.place[j + 2] + dy * p.place[j + 3]);
        else {
            float u = (dx * p.bend[j] + dy * p.bend[j + 1]) * p.place[j + 2], v = (-dx * p.bend[j + 1] + dy * p.bend[j]) * p.place[j + 3];
            k = 1 - smooth(1 - p.bend[j + 2], 1, (float) Math.sqrt(u * u + v * v));
            if (kind == 1) k *= (float) Math.exp(-(square((pick[0] - p.pick[j]) * .7f) + square(pick[1] - p.pick[j + 1]) + square(pick[2] - p.pick[j + 2])) * p.pick[j + 3]);
        }
        return p.more[j + 3] > .5f ? 1 - k : k;
    }

    private float aspect() { return m == null ? 1 : (float) m.w / m.h; }
    private static float square(float v) { return v * v; }
    private static float max(float[] c) { return Math.max(c[0], Math.max(c[1], c[2])); }
    private static float min(float[] c) { return Math.min(c[0], Math.min(c[1], c[2])); }
    private static void tone(float[] c, float hi, float lo) { float a = max(c), b = min(c), k = (hi - lo) / Math.max(a - b, 1e-5f); for (int i = 0; i < 3; i++) c[i] = lo + (c[i] - b) * k; }

    private float tones(float v, int k) { float x = Math.max(0, Math.min(1, v)) * (Plan.TONES - 1); int i = Math.min(Plan.TONES - 2, (int) x); float f = x - i; return p.tones[i * 4 + k] * (1 - f) + p.tones[i * 4 + 4 + k] * f; }

    private void hues(float hue, float[] o) {
        double x = hue / (2 * Math.PI) * Plan.HUES - .5; x -= Math.floor(x / Plan.HUES) * Plan.HUES; int i = (int) x % Plan.HUES, j = (i + 1) % Plan.HUES; float f = (float) (x - Math.floor(x));
        for (int k = 0; k < 3; k++) o[k] = p.hues[i * 4 + k] * (1 - f) + p.hues[j * 4 + k] * f;
    }

    /** A whole small picture, for trying things out. Noise, grain and drawn spots are left out. */
    public static Rgb picture(Rgb s, Plan p, Maps m, Warp warp) {
        int w = s.w, h = s.h; byte[] o = new byte[w * h * 3]; Develop d = new Develop(p, m); float[] table = new float[256], c = new float[3], l = new float[w * h];
        for (int i = 0; i < 256; i++) table[i] = Colour.toLinear(i / 255f);
        for (int i = 0; i < w * h; i++) l[i] = Colour.light(Colour.luma(table[s.px[i * 3] & 255], table[s.px[i * 3 + 1] & 255], table[s.px[i * 3 + 2] & 255]));
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x; for (int k = 0; k < 3; k++) c[k] = table[s.px[i * 3 + k] & 255];
            double sx = (x + .5) / w, sy = (y + .5) / h, ox = sx, oy = sy; if (warp != null) { double[] q = warp.output(sx, sy); ox = q[0]; oy = q[1]; }
            d.pixel(c, sx, sy, Math.max(0, Math.min(1, ox)), Math.max(0, Math.min(1, oy)), l[i], l[i], l[i], null);
            for (int k = 0; k < 3; k++) o[i * 3 + k] = (byte) Math.round(c[k] * 255);
        }
        return new Rgb(w, h, o);
    }
}
