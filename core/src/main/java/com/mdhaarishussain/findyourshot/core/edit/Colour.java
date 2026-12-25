package com.mdhaarishussain.findyourshot.core.edit;

/**
 * The colour maths that everything else stands on. Light is added and multiplied as real light (linear), and judged the way eyes judge it:
 * {@link #light} for how bright something looks, and Oklab (Björn Ottosson, public domain) for hue and strength of colour.
 */
public final class Colour {
    private Colour() {}

    /** Share of red, green and blue in the brightness of an sRGB pixel. */
    static final float LR = .2126f, LG = .7152f, LB = .0722f;

    /** From the numbers in a file (0 to 1) to real light. */
    public static float toLinear(float e) { return e <= .04045f ? e / 12.92f : (float) Math.pow((e + .055f) / 1.055f, 2.4); }

    /** From real light back to the numbers in a file. */
    public static float toFile(float l) { return l <= .0031308f ? l * 12.92f : (float) (1.055 * Math.pow(l, 1 / 2.4) - .055); }

    public static float luma(float r, float g, float b) { return LR * r + LG * g + LB * b; }

    /** How bright an amount of light looks, 0 to 1. A plain power, so twice the light is always the same step up. */
    public static float light(float y) { return y <= 0 ? 0 : (float) Math.pow(y, 1 / 2.4); }

    public static void toLab(float r, float g, float b, float[] o) {
        float l = (float) Math.cbrt(.4122214708f * r + .5363325363f * g + .0514459929f * b);
        float m = (float) Math.cbrt(.2119034982f * r + .6806995451f * g + .1073969566f * b);
        float s = (float) Math.cbrt(.0883024619f * r + .2817188376f * g + .6299787005f * b);
        o[0] = .2104542553f * l + .7936177850f * m - .0040720468f * s;
        o[1] = 1.9779984951f * l - 2.4285922050f * m + .4505937099f * s;
        o[2] = .0259040371f * l + .7827717662f * m - .8086757660f * s;
    }

    public static void fromLab(float L, float a, float b, float[] o) {
        float l = L + .3963377774f * a + .2158037573f * b, m = L - .1055613458f * a - .0638541728f * b, s = L - .0894841775f * a - 1.2914855480f * b;
        l = l * l * l; m = m * m * m; s = s * s * s;
        o[0] = 4.0767416621f * l - 3.3077115913f * m + .2309699292f * s;
        o[1] = -1.2684380046f * l + 2.6097574011f * m - .3413193965f * s;
        o[2] = -.0041960863f * l - .7034186147f * m + 1.7076147010f * s;
    }

    /** Pulls a colour that no screen can show towards grey of the same brightness until it fits, so that it doesn't turn into another hue. */
    static void fit(float[] c) {
        float y = Math.max(0, Math.min(1, luma(c[0], c[1], c[2]))), t = 1;
        for (float v : c) { if (v > 1) t = Math.min(t, (1 - y) / (v - y)); else if (v < 0) t = Math.min(t, y / (y - v)); }
        for (int i = 0; i < 3; i++) c[i] = Math.max(0, Math.min(1, y + t * (c[i] - y)));
    }

    /** A colour to show on a button or a wheel, packed the way Android wants it. @param hue degrees on Oklab's circle */
    public static int show(double bright, double strong, double hue) {
        float[] c = new float[3]; double h = Math.toRadians(hue); fromLab((float) bright, (float) (Math.cos(h) * strong), (float) (Math.sin(h) * strong), c); fit(c);
        return 255 << 24 | Math.round(toFile(c[0]) * 255) << 16 | Math.round(toFile(c[1]) * 255) << 8 | Math.round(toFile(c[2]) * 255);
    }

    // ---- white balance ----

    private static final double[] CONE = {.8951, .2664, -.1614, -.7502, 1.7135, .0367, .0389, -.0685, 1.0296};          // Bradford
    private static final double[] XYZ = {.4123908, .3575843, .1804808, .2126390, .7151687, .0721923, .0193308, .1191948, .9505322};

    /**
     * The matrix that makes the picture look as if its light had been warmer or cooler, and greener or more magenta.
     *
     * @param warmth -1 (cool) to 1 (warm) @param tint -1 (green) to 1 (magenta) @return nine numbers, row by row, for real light. Grey keeps its brightness.
     */
    public static float[] whiteBalance(double warmth, double tint) {
        double[] from = locus(6504), to = locus(1e6 / (1e6 / 6504 + 78 * warmth)), next = locus(1e6 / (1e6 / 6504 + 78 * warmth + 1));
        // Along the line from candle to sky light, and square to it for the tint, on the magenta side.
        double du = next[0] - to[0], dv = next[1] - to[1], n = Math.hypot(du, dv), pu = dv / n, pv = -du / n, side = pv > 0 ? -1 : 1, u0 = .197830, v0 = .312209;
        double u = u0 + to[0] - from[0] + tint * .02 * side * pu, v = v0 + to[1] - from[1] + tint * .02 * side * pv;
        double[] a = cones(u0, v0), b = cones(u, v), m = mul(CONE, XYZ), scaled = new double[9];
        for (int i = 0; i < 9; i++) scaled[i] = m[i] * b[i / 3] / a[i / 3];
        double[] r = mul(inverse(m), scaled); double y = 0;
        for (int i = 0; i < 9; i++) y += r[i] * new double[] {LR, LG, LB}[i / 3];
        float[] o = new float[9];
        for (int i = 0; i < 9; i++) o[i] = (float) (r[i] / y);
        return o;
    }

    /** Colour of a glowing body at a temperature, in the CIE 1960 diagram (Krystek's fit). */
    private static double[] locus(double t) {
        return new double[] {
            (.860117757 + 1.54118254e-4 * t + 1.28641212e-7 * t * t) / (1 + 8.42420235e-4 * t + 7.08145163e-7 * t * t),
            (.317398726 + 4.22806245e-5 * t + 4.20481691e-8 * t * t) / (1 - 2.89741816e-5 * t + 1.61456053e-7 * t * t)};
    }

    private static double[] cones(double u, double v) {
        double d = 2 * u - 8 * v + 4, x = 3 * u / d, y = 2 * v / d, X = x / y, Z = (1 - x - y) / y;
        return new double[] {CONE[0] * X + CONE[1] + CONE[2] * Z, CONE[3] * X + CONE[4] + CONE[5] * Z, CONE[6] * X + CONE[7] + CONE[8] * Z};
    }

    static double[] mul(double[] a, double[] b) {
        double[] o = new double[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) o[i * 3 + j] += a[i * 3 + k] * b[k * 3 + j];
        return o;
    }

    static double[] inverse(double[] m) {
        double a = m[4] * m[8] - m[5] * m[7], b = m[5] * m[6] - m[3] * m[8], c = m[3] * m[7] - m[4] * m[6], d = m[0] * a + m[1] * b + m[2] * c;
        return new double[] {a / d, (m[2] * m[7] - m[1] * m[8]) / d, (m[1] * m[5] - m[2] * m[4]) / d, b / d, (m[0] * m[8] - m[2] * m[6]) / d, (m[2] * m[3] - m[0] * m[5]) / d, c / d, (m[1] * m[6] - m[0] * m[7]) / d, (m[0] * m[4] - m[1] * m[3]) / d};
    }
}
