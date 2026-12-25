package com.mdhaarishussain.findyourshot.core.edit;

/** An edit worked out into the numbers that every pixel needs. {@link Develop} and the app's graphics code both start from this, so they can't drift apart. */
public final class Plan {
    public static final int TONES = 1024, HUES = 256;

    public final float exposure, highlights, shadows, texture, clarity, haze, sharpen, noise, colourNoise, vibrance, saturation, grain, grainCells, vignette, lookStrength, glow;
    /** Row by row, for real light. */
    public final float[] white;
    /** How far above white the light can get before the soft shoulder brings it back. */
    public final float peak;
    /** Four numbers a step: the red, green and blue curves, then the tone curve for all three. */
    public final float[] tones;
    /** Four numbers a step around the circle of hues: turn in radians, strength times, brightness, 0. */
    public final float[] hues;
    /** Shadows, middle, highlights: a and b in Oklab, brightness, 0. */
    public final float[] grade = new float[12];
    /** Where shadows end and highlights begin. */
    public final float gradeLow, gradeHigh;
    /** The look as a cube of colours, or null. */
    public final Cube look;
    public final float[] air;
    /** The light that spills over from bright places, or null, and the colour it is given: the photo's own white balance, the glow's warmth and the exposure, in one matrix, row by row. */
    public final Bloom bloom;
    public final float[] spill = new float[9];

    /** The spots, eight numbers each and more, laid out the way the graphics code wants them. */
    public final int spots;
    public final float[] place = new float[Spot.MOST * 4], bend = new float[Spot.MOST * 4], pick = new float[Spot.MOST * 4], more = new float[Spot.MOST * 4], by1 = new float[Spot.MOST * 4], by2 = new float[Spot.MOST * 4];

    public Plan(Edit e, Cube look, float[] air, double aspect) { this(e, look, air, aspect, null); }

    /** @param look the edit's look, already loaded, or null @param aspect width over height of the photo as it was taken @param bloom the spilled light, when the edit wants any */
    public Plan(Edit e, Cube look, float[] air, double aspect, Bloom bloom) {
        exposure = e.get(Dial.EXPOSURE) / 100 * 2.5f; highlights = s(e, Dial.HIGHLIGHTS); shadows = s(e, Dial.SHADOWS); texture = s(e, Dial.TEXTURE); clarity = s(e, Dial.CLARITY); haze = s(e, Dial.HAZE);
        sharpen = s(e, Dial.SHARPEN); noise = s(e, Dial.NOISE); colourNoise = s(e, Dial.COLOUR_NOISE); vibrance = s(e, Dial.VIBRANCE); saturation = s(e, Dial.SATURATION);
        grain = s(e, Dial.GRAIN); grainCells = (float) (1700 * Math.pow(2, -s(e, Dial.GRAIN_SIZE))); vignette = s(e, Dial.VIGNETTE);
        white = Colour.whiteBalance(s(e, Dial.WARMTH), s(e, Dial.TINT));
        float most = 0; for (int i = 0; i < 3; i++) most = Math.max(most, white[i * 3] + white[i * 3 + 1] + white[i * 3 + 2]);
        peak = most; this.look = e.lookStrength > 0 ? look : null; lookStrength = e.lookStrength / 100; this.air = air;
        this.bloom = bloom; glow = s(e, Dial.GLOW); float[] warm = Bloom.tint(s(e, Dial.GLOW_WARMTH)); float more_ = (float) Math.pow(2, exposure); for (int i = 0; i < 9; i++) spill[i] = white[i] * warm[i / 3] * more_;
        tones = tones(e); hues = hues(e);
        for (int i = 0; i < 3; i++) {
            double h = Math.toRadians(e.grade[i][0]), a = e.grade[i][1] / 100 * .09;
            grade[i * 4] = (float) (Math.cos(h) * a); grade[i * 4 + 1] = (float) (Math.sin(h) * a); grade[i * 4 + 2] = e.grade[i][2] / 100 * .16f;
        }
        gradeLow = .55f + e.gradeBalance / 100 * .25f; gradeHigh = .45f + e.gradeBalance / 100 * .25f;
        int n = 0; float ax = (float) Math.min(1, aspect), ay = (float) Math.min(1, 1 / aspect);
        for (Spot s : e.spots) {
            if (n == Spot.MOST) break;
            int i = n * 4; double t = Math.toRadians(s.turn);
            if (s.kind == Spot.Kind.LINE) { place[i] = s.x; place[i + 1] = s.y; float dx = (s.x2 - s.x) * ax, dy = (s.y2 - s.y) * ay, l = Math.max(1e-6f, dx * dx + dy * dy); place[i + 2] = dx / l; place[i + 3] = dy / l; }
            else { place[i] = s.x; place[i + 1] = s.y; place[i + 2] = 1 / Math.max(.004f, s.rx); place[i + 3] = 1 / Math.max(.004f, s.kind == Spot.Kind.POINT ? s.rx : s.ry); }
            bend[i] = (float) Math.cos(t); bend[i + 1] = (float) Math.sin(t); bend[i + 2] = Math.max(.02f, s.soft); bend[i + 3] = s.drawn() ? 3 : s.kind == Spot.Kind.LINE ? 2 : s.kind == Spot.Kind.POINT ? 1 : 0;
            pick[i] = s.colour[0]; pick[i + 1] = s.colour[1]; pick[i + 2] = s.colour[2]; double reach = .025 + .28 * s.reach * s.reach; pick[i + 3] = (float) (1 / (2 * reach * reach));
            float[] g = Colour.whiteBalance(s.by[Spot.Does.WARMTH.ordinal()] / 100, s.by[Spot.Does.TINT.ordinal()] / 100);
            for (int k = 0; k < 3; k++) more[i + k] = g[k * 3] + g[k * 3 + 1] + g[k * 3 + 2];
            more[i + 3] = s.outside ? 1 : 0;
            by1[i] = s.by[Spot.Does.LIGHT.ordinal()] / 100 * 2; by1[i + 1] = s.by[Spot.Does.CONTRAST.ordinal()] / 100; by1[i + 2] = s.by[Spot.Does.HIGHLIGHTS.ordinal()] / 100; by1[i + 3] = s.by[Spot.Does.SHADOWS.ordinal()] / 100;
            by2[i] = s.by[Spot.Does.COLOUR.ordinal()] / 100; by2[i + 1] = s.by[Spot.Does.CLARITY.ordinal()] / 100; by2[i + 2] = s.by[Spot.Does.GLOW.ordinal()] / 100; by2[i + 3] = s.by[Spot.Does.HAZE.ordinal()] / 100;
            n++;
        }
        spots = n;
    }

    private static float s(Edit e, Dial d) { return e.get(d) / 100; }

    /** Contrast, white and black point and the person's own curves, one after the other, for values as they stand in a file. */
    private static float[] tones(Edit e) {
        float[] o = new float[TONES * 4]; double c = s(e, Dial.CONTRAST), w = s(e, Dial.WHITES), b = s(e, Dial.BLACKS);
        for (int i = 0; i < TONES; i++) {
            float x = i / (TONES - 1f); double v = contrast(x, c);
            v += w * .22 * Math.pow(Math.max(0, v), 2.6) + b * .17 * Math.pow(Math.max(0, 1 - v), 4.5);
            o[i * 4 + 3] = e.curves[0].at((float) Math.max(0, Math.min(1, v)));
            for (int k = 0; k < 3; k++) o[i * 4 + k] = e.curves[k + 1].at(x);
        }
        return o;
    }

    /** Steeper or flatter around the middle grey of a photo (.46 in a file), with black and white held in place. */
    static double contrast(double v, double c) {
        final double m = .46; double g = 1 + .85 * c;
        if (c >= 0) return v < m ? m * Math.pow(Math.max(0, v) / m, g) : 1 - (1 - m) * Math.pow(Math.max(0, 1 - v) / (1 - m), g);
        return v - c * .8 * v * (1 - v) * (1 - 2 * v);
    }

    private static float[] hues(Edit e) {
        float[] o = new float[HUES * 4]; int n = Edit.BAND_AT.length;
        for (int i = 0; i < HUES; i++) {
            double h = (i + .5) * 360 / HUES; int k = n - 1; for (int j = 0; j < n; j++) if (Edit.BAND_AT[j] <= h) k = j; if (h < Edit.BAND_AT[0]) k = n - 1;
            double a = Edit.BAND_AT[k], b = Edit.BAND_AT[(k + 1) % n]; double span = (b - a + 360) % 360, t = ((h - a + 360) % 360) / span; t = t * t * (3 - 2 * t);
            float[] p = e.bands[k], q = e.bands[(k + 1) % n]; double turn = p[0] * (1 - t) + q[0] * t, sat = p[1] * (1 - t) + q[1] * t, lum = p[2] * (1 - t) + q[2] * t;
            o[i * 4] = (float) (Math.toRadians(turn / 100 * 38)); o[i * 4 + 1] = (float) (1 + sat / 100 * (sat > 0 ? .9 : 1)); o[i * 4 + 2] = (float) (lum / 100 * .42);
        }
        return o;
    }
}
