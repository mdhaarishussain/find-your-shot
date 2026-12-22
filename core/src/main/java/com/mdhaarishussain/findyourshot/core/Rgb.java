package com.mdhaarishussain.findyourshot.core;

/** A small colour picture, three bytes a pixel, with the few resizing steps the models need. */
public final class Rgb {
    public final int w, h;
    public final byte[] px;

    public Rgb(int w, int h, byte[] px) {
        if (px.length != w * h * 3) throw new IllegalArgumentException("size");
        this.w = w; this.h = h; this.px = px;
    }

    /** From Android's packed ARGB pixels. */
    public static Rgb fromArgb(int[] argb, int w, int h) {
        byte[] p = new byte[w * h * 3];
        for (int i = 0, j = 0; i < w * h; i++) {
            int c = argb[i];
            p[j++] = (byte) (c >> 16); p[j++] = (byte) (c >> 8); p[j++] = (byte) c;
        }
        return new Rgb(w, h, p);
    }

    /** Shrinks by averaging so that the longer side is at most {@code max}. Never enlarges. */
    public Rgb fit(int max) {
        int longest = Math.max(w, h);
        if (longest <= max) return this;
        double s = (double) max / longest;
        int nw = Math.max(1, (int) Math.round(w * s)), nh = Math.max(1, (int) Math.round(h * s));
        byte[] out = new byte[nw * nh * 3];
        double fx = (double) w / nw, fy = (double) h / nh;
        for (int y = 0; y < nh; y++) {
            int ya = (int) (y * fy), yb = Math.min(h, Math.max(ya + 1, (int) ((y + 1) * fy)));
            for (int x = 0; x < nw; x++) {
                int xa = (int) (x * fx), xb = Math.min(w, Math.max(xa + 1, (int) ((x + 1) * fx)));
                int r = 0, g = 0, b = 0, n = (xb - xa) * (yb - ya);
                for (int yy = ya; yy < yb; yy++) for (int xx = xa, i = (yy * w + xa) * 3; xx < xb; xx++) {
                    r += px[i++] & 255; g += px[i++] & 255; b += px[i++] & 255;
                }
                int o = (y * nw + x) * 3;
                out[o] = (byte) ((r + n / 2) / n); out[o + 1] = (byte) ((g + n / 2) / n); out[o + 2] = (byte) ((b + n / 2) / n);
            }
        }
        return new Rgb(nw, nh, out);
    }

    /** Bilinear resize to channel-first floats (0 to 255), pixel centres aligned. */
    float[] planes(int nw, int nh) {
        float[] out = new float[3 * nw * nh];
        double fx = (double) w / nw, fy = (double) h / nh;
        int[] xi = new int[nw]; float[] xf = new float[nw];
        for (int x = 0; x < nw; x++) {
            double s = Math.max(0, Math.min(w - 1.0, (x + .5) * fx - .5)); xi[x] = Math.min((int) s, Math.max(0, w - 2)); xf[x] = (float) (s - xi[x]);
        }
        int dx = w > 1 ? 3 : 0;
        for (int y = 0; y < nh; y++) {
            double s = Math.max(0, Math.min(h - 1.0, (y + .5) * fy - .5)); int yi = Math.min((int) s, Math.max(0, h - 2)); float yf = (float) (s - yi);
            int a = yi * w * 3, b = h > 1 ? a + w * 3 : a;
            for (int x = 0; x < nw; x++) for (int c = 0; c < 3; c++) {
                int i = xi[x] * 3 + c; float f = xf[x];
                float t = (px[a + i] & 255) * (1 - f) + (px[a + i + dx] & 255) * f, u = (px[b + i] & 255) * (1 - f) + (px[b + i + dx] & 255) * f;
                out[(c * nh + y) * nw + x] = t * (1 - yf) + u * yf;
            }
        }
        return out;
    }

    // ---- inputs for the three models ----

    /** Width and height the crop model wants: shorter side about 256, both multiples of 32. */
    public int[] cropSize() {
        double s = 256.0 / Math.min(w, h);
        return new int[] {(int) Math.rint(w * s / 32) * 32, (int) Math.rint(h * s / 32) * 32};
    }

    public float[] cropInput(int nw, int nh) {
        float[] p = planes(nw, nh); float[] m = {.485f, .456f, .406f}, d = {.229f, .224f, .225f}; int n = nw * nh;
        for (int c = 0; c < 3; c++) for (int i = c * n; i < (c + 1) * n; i++) p[i] = (p[i] / 256f - m[c]) / d[c];
        return p;
    }

    /** Fits the picture into the top left of a grey square, blue first, as the object finder was trained. */
    public float[] thingsInput(int side) {
        double r = Math.min((double) side / h, (double) side / w); int nw = (int) (w * r), nh = (int) (h * r);
        float[] p = planes(nw, nh), out = new float[3 * side * side]; java.util.Arrays.fill(out, 114f);
        for (int c = 0; c < 3; c++) for (int y = 0; y < nh; y++) System.arraycopy(p, ((2 - c) * nh + y) * nw, out, (c * side + y) * side, nw);
        return out;
    }

    public float[] ratingInput() {
        int s = 224, n = s * s; float[] out = new float[3 * n];
        for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
            int i = ((int) ((long) y * h / s) * w + (int) ((long) x * w / s)) * 3;
            for (int c = 0; c < 3; c++) out[c * n + y * s + x] = (px[i + c] & 255) / 127.5f - 1f;
        }
        return out;
    }
}
