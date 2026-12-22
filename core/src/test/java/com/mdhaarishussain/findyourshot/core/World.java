package com.mdhaarishussain.findyourshot.core;

import java.util.Random;

/** A pretend scene and a pretend phone camera that turns, zooms, shakes, blurs and changes its exposure. For tests only. */
final class World {
    final int w, h; final byte[] grey; final double f; final Random rnd = new Random(7);

    /** @param widest degrees that the longer side of the scene picture covers */
    World(byte[] grey, int w, int h, double widest) { this.grey = grey; this.w = w; this.h = h; f = Math.max(w, h) / 2.0 / Math.tan(Math.toRadians(widest) / 2); }

    /** A made-up scene: soft blobs of many sizes, so that no picture file is needed. */
    static World blobs(int w, int h, double widest, long seed) {
        Random r = new Random(seed); double[] a = new double[w * h];
        for (int k = 0; k < 900; k++) {
            double cx = r.nextDouble() * w, cy = r.nextDouble() * h, s = 4 + 60 * Math.pow(r.nextDouble(), 3), v = (r.nextDouble() - .5) * 160; boolean hard = r.nextBoolean();
            int R = (int) (s * 2.5);
            for (int y = (int) Math.max(0, cy - R); y < Math.min(h, cy + R); y++) for (int x = (int) Math.max(0, cx - R); x < Math.min(w, cx + R); x++) {
                double d = Math.hypot(x - cx, y - cy) / s; a[y * w + x] = hard ? (Math.max(Math.abs(x - cx), Math.abs(y - cy)) < s ? 128 + v : a[y * w + x]) : a[y * w + x] + v * Math.exp(-d * d / 2);
            }
        }
        byte[] g = new byte[w * h];
        for (int i = 0; i < g.length; i++) g[i] = (byte) Math.max(0, Math.min(255, 110 + a[i] * .7));
        return new World(g, w, h, widest);
    }

    private World half;

    private World half() {
        if (half != null) return half;
        int nw = w / 2, nh = h / 2; byte[] g = new byte[nw * nh];
        for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) {
            int i = 2 * y * w + 2 * x; g[y * nw + x] = (byte) (((grey[i] & 255) + (grey[i + 1] & 255) + (grey[i + w] & 255) + (grey[i + w + 1] & 255) + 2) / 4);
        }
        return half = new World(g, nw, nh, 2 * Math.toDegrees(Math.atan(Math.max(w, h) / 2.0 / f)));
    }

    double at(double x, double y) {
        x = Math.max(0, Math.min(w - 1.001, x)); y = Math.max(0, Math.min(h - 1.001, y)); int xi = (int) x, yi = (int) y; double fx = x - xi, fy = y - yi; int i = yi * w + xi;
        return ((grey[i] & 255) * (1 - fx) + (grey[i + 1] & 255) * fx) * (1 - fy) + ((grey[i + w] & 255) * (1 - fx) + (grey[i + w + 1] & 255) * fx) * fy;
    }

    /** What the camera sees after turning by r (scene to camera) with this focal length, size vw x vh. */
    byte[] shot(double[] r, double cf, int vw, int vh, double gain, double bias, double noise, double[] smear) {
        if (f / cf > 3) return half().shot(r, cf, vw, vh, gain, bias, noise, smear);
        byte[] o = new byte[vw * vh]; int ss = 2, reps = smear == null ? 1 : 3;
        for (int y = 0; y < vh; y++) for (int x = 0; x < vw; x++) {
            double s = 0; int n = 0;
            for (int m = 0; m < reps; m++) for (int a = 0; a < ss; a++) for (int b = 0; b < ss; b++) {
                double px = x + (a + .5) / ss - vw / 2.0, py = y + (b + .5) / ss - vh / 2.0;
                if (smear != null) { px += smear[0] * (m / 2.0 - .5); py += smear[1] * (m / 2.0 - .5); }
                px /= cf; py /= cf; double X = r[0] * px + r[3] * py + r[6], Y = r[1] * px + r[4] * py + r[7], Z = r[2] * px + r[5] * py + r[8];
                s += at(f * X / Z + w / 2.0 - .5, f * Y / Z + h / 2.0 - .5); n++;
            }
            o[y * vw + x] = (byte) Math.max(0, Math.min(255, Math.round(s / n * gain + bias + rnd.nextGaussian() * noise)));
        }
        return o;
    }
}
