package com.mdhaarishussain.findyourshot.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Keeps a spot in the scanned picture pinned to the world while the phone turns and zooms.
 *
 * It compares each small grey camera picture with the scanned one and finds the turn (three angles) and zoom that lay one over
 * the other. A turning camera changes the picture in exactly that way, so four numbers are enough. Everything is plain Java and
 * runs in a few milliseconds.
 */
public final class Tracker {
    private static final int LEVELS = 4;
    private static final int[] CELL = {4, 3, 2, 2};

    /** A grey picture with half, quarter and eighth size copies. */
    static final class Pic {
        final int[] w = new int[LEVELS], h = new int[LEVELS];
        final float[][] px = new float[LEVELS][];

        Pic(byte[] grey, int w0, int h0) {
            w[0] = w0; h[0] = h0; px[0] = new float[w0 * h0];
            for (int i = 0; i < px[0].length; i++) px[0][i] = grey[i] & 255;
            for (int l = 1; l < LEVELS; l++) {
                int pw = w[l - 1], nw = w[l] = pw / 2, nh = h[l] = h[l - 1] / 2; float[] a = px[l - 1], b = px[l] = new float[nw * nh];
                for (int y = 0; y < nh; y++) for (int x = 0, i = 2 * y * pw; x < nw; x++, i += 2) b[y * nw + x] = (a[i] + a[i + 1] + a[i + pw] + a[i + pw + 1]) * .25f;
            }
        }
    }

    private static final class Key {
        Pic pic; double[] r; double f; double[][] pts = new double[LEVELS][];
    }

    /** How the scan maps to the current view: a turn and the current zoom (focal length in pixels). */
    public static final class Pose {
        final double[] r; final double f;
        Pose(double[] r, double f) { this.r = r; this.f = f; }
    }

    private final int w, h;
    private final double f0;
    private final List<Key> keys = new ArrayList<>();
    private Pose pose;
    private double quality;
    private int bad;

    /**
     * @param grey the scanned picture, w x h, upright
     * @param widest how many degrees the longer side of that picture covers
     */
    public Tracker(byte[] grey, int w, int h, double widest) {
        this.w = w; this.h = h; f0 = Math.max(w, h) / 2.0 / Math.tan(Math.toRadians(widest) / 2);
        double[] eye = {1, 0, 0, 0, 1, 0, 0, 0, 1}; pose = new Pose(eye, f0); keys.add(key(new Pic(grey, w, h), pose));
    }

    public boolean lost() { return bad > 0; }
    /** Pictures in a row that could not be matched. */
    public int misses() { return bad; }
    public double quality() { return quality; }
    public double zoom() { return pose.f / f0; }

    /** Tells the tracker what the zoom is now, compared with the scan, after a jump that it can't follow by itself. */
    public void zoomIs(double z) { if (z > .1 && z < 20) pose = new Pose(pose.r, f0 * z); }

    /** Looks at the next camera picture. @return true while the spot is held. */
    public boolean next(byte[] grey) {
        Pic cur = new Pic(grey, w, h); Pose was = pose; Key k = best(was);
        Fit fit = align(k, cur, was, bad > 0 ? 3 : 2);
        if (!fit.ok) {
            Fit wide = search(cur, was);
            if (wide != null) fit = wide;
        }
        quality = fit.ncc;
        if (!fit.ok) { bad++; return false; }
        bad = 0; pose = fit.pose;
        if (keys.size() < 12 && fit.ncc > .85) {
            double most = 0;
            for (Key q : keys) most = Math.max(most, cover(q, pose));
            if (most < .62) keys.add(key(cur, pose));
        }
        return true;
    }

    /** Where a point of the scan is in the current view, both in small-picture pixels. Null when it is behind the camera. */
    public double[] map(double x, double y) {
        double[] p = apply(pose.r, (x - cx(0, w)) / f0, (y - cx(0, h)) / f0);
        return p[2] < .05 ? null : new double[] {pose.f * p[0] / p[2] + cx(0, w), pose.f * p[1] / p[2] + cx(0, h)};
    }

    /** Which way a point lies, even when it is far outside the view: a unit step right and down. */
    public double[] way(double x, double y) {
        double[] p = apply(pose.r, (x - cx(0, w)) / f0, (y - cx(0, h)) / f0); double n = Math.hypot(p[0], p[1]);
        return n < 1e-9 ? new double[] {0, 0} : new double[] {p[0] / n, p[1] / n};
    }

    // ---------------------------------------------------------------------------------------------------------------

    private static double cx(int level, int size) { return (size >> level) / 2.0 - .5; }

    private static double[] apply(double[] r, double x, double y) {
        return new double[] {r[0] * x + r[1] * y + r[2], r[3] * x + r[4] * y + r[5], r[6] * x + r[7] * y + r[8]};
    }

    private static double[] mul(double[] a, double[] b) {
        double[] c = new double[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) c[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
        return c;
    }

    private static double[] back(double[] a) { return new double[] {a[0], a[3], a[6], a[1], a[4], a[7], a[2], a[5], a[8]}; }

    /** The turn by a small angle around each axis. */
    static double[] turn(double x, double y, double z) {
        double t = Math.sqrt(x * x + y * y + z * z);
        if (t < 1e-12) return new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1};
        double s = Math.sin(t) / t, c = (1 - Math.cos(t)) / (t * t), k = Math.cos(t);
        return new double[] {k + c * x * x, c * x * y - s * z, c * x * z + s * y, c * x * y + s * z, k + c * y * y, c * y * z - s * x, c * x * z - s * y, c * y * z + s * x, k + c * z * z};
    }

    private Key key(Pic p, Pose at) {
        Key k = new Key(); k.pic = p; k.r = at.r; k.f = at.f;
        for (int l = 0; l < LEVELS; l++) {
            int lw = p.w[l], lh = p.h[l], c = CELL[l], n = 0; float[] a = p.px[l]; double[] pts = new double[((lw / c) + 1) * ((lh / c) + 1) * 3];
            for (int y = 1; y < lh - 1; y += c) for (int x = 1; x < lw - 1; x += c) {
                float top = l == 0 ? 6 : 3; int bx = -1, by = 0;
                for (int yy = y; yy < Math.min(y + c, lh - 1); yy++) for (int xx = x; xx < Math.min(x + c, lw - 1); xx++) {
                    int i = yy * lw + xx; float g = Math.abs(a[i + 1] - a[i - 1]) + Math.abs(a[i + lw] - a[i - lw]);
                    if (g > top) { top = g; bx = xx; by = yy; }
                }
                if (bx >= 0) { pts[n++] = bx; pts[n++] = by; pts[n++] = a[by * lw + bx]; }
            }
            k.pts[l] = Arrays.copyOf(pts, n);
        }
        return k;
    }

    /** How much of the view at this pose the keyframe shows, 0 to 1. */
    private double cover(Key k, Pose at) {
        double[] r = mul(k.r, back(at.r)); int in = 0;
        for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) {
            double[] p = apply(r, (w * (i + .5) / 5 - w / 2.0) / at.f, (h * (j + .5) / 5 - h / 2.0) / at.f);
            if (p[2] > .05 && Math.abs(k.f * p[0] / p[2]) < w / 2.0 && Math.abs(k.f * p[1] / p[2]) < h / 2.0) in++;
        }
        return in / 25.0;
    }

    /** The scan itself whenever it still shows about half of the view, since it never drifts; otherwise the best later picture. */
    private Key best(Pose at) {
        Key b = keys.get(0); double top = cover(b, at);
        if (top > .5) return b;
        for (Key k : keys) { double c = cover(k, at) * (Math.max(k.f / at.f, at.f / k.f) > 3 ? .5 : 1); if (c > top + .08) { top = c; b = k; } }
        return b;
    }

    private static final class Fit {
        Pose pose; double ncc; boolean ok; int used;
    }

    private Fit align(Key k, Pic cur, Pose start, int coarsest) {
        double[] rel = mul(start.r, back(k.r)); double f = start.f; Fit out = new Fit(); double gain = 1, bias = 0; double[] resid = null;
        for (int l = coarsest; l >= 0; l--) {
            double[] pts = k.pts[l]; int n = pts.length / 3;
            if (n < 12) continue;
            int lc = (int) Math.max(0, Math.min(LEVELS - 1, l + Math.round(Math.log(f / k.f) / Math.log(2))));
            float[] img = cur.px[lc]; int iw = cur.w[lc], ih = cur.h[lc]; double kf = k.f / (1 << l), kx = cx(l, w), ky = cx(l, h), ox = cx(lc, w), oy = cx(lc, h);
            if (resid == null || resid.length < n) resid = new double[n];
            double sigma = 30;
            for (int it = 0; it < (l == 0 ? 8 : 12); it++) {
                double cf = f / (1 << lc); double[] A = new double[36], g = new double[6]; int used = 0;
                double st = 0, si = 0, stt = 0, sii = 0, sti = 0, sw = 0;
                for (int i = 0; i < n; i++) {
                    double x = (pts[i * 3] - kx) / kf, y = (pts[i * 3 + 1] - ky) / kf, t = pts[i * 3 + 2];
                    double pz = rel[6] * x + rel[7] * y + rel[8];
                    if (pz < .05) continue;
                    double p = (rel[0] * x + rel[1] * y + rel[2]) / pz, q = (rel[3] * x + rel[4] * y + rel[5]) / pz, u = cf * p + ox, v = cf * q + oy;
                    if (u < 1 || v < 1 || u >= iw - 2 || v >= ih - 2) continue;
                    int ui = (int) u, vi = (int) v, a = vi * iw + ui; double fu = u - ui, fv = v - vi;
                    double i00 = img[a], i10 = img[a + 1], i01 = img[a + iw], i11 = img[a + iw + 1];
                    double val = (i00 * (1 - fu) + i10 * fu) * (1 - fv) + (i01 * (1 - fu) + i11 * fu) * fv;
                    double gx = (i10 - i00) * (1 - fv) + (i11 - i01) * fv, gy = (i01 - i00) * (1 - fu) + (i11 - i10) * fu;
                    double r = val - gain * t - bias, s = r / (2.4 * sigma), wt = 1 / (1 + s * s); resid[used++] = Math.abs(r);
                    double jx = gx * cf, jy = gy * cf;
                    double[] J = {-p * q * jx - (1 + q * q) * jy, (1 + p * p) * jx + p * q * jy, -q * jx + p * jy, p * jx + q * jy, -t, -1};
                    for (int a1 = 0; a1 < 6; a1++) { double wj = wt * J[a1]; g[a1] -= wj * r; for (int b1 = a1; b1 < 6; b1++) A[a1 * 6 + b1] += wj * J[b1]; }
                    sw += wt; st += wt * t; si += wt * val; stt += wt * t * t; sii += wt * val * val; sti += wt * t * val;
                }
                if (used < 12) return out;
                double vt = stt / sw - st * st / sw / sw, vi = sii / sw - si * si / sw / sw; out.ncc = (sti / sw - st * si / sw / sw) / Math.sqrt(Math.max(1e-6, vt * vi)); out.used = used;
                double[] sorted = Arrays.copyOf(resid, used); Arrays.sort(sorted); sigma = Math.max(1.5, 1.4826 * sorted[used / 2]);
                for (int a1 = 0; a1 < 6; a1++) { A[a1 * 7] *= 1.0001; A[a1 * 7] += 1e-6; for (int b1 = 0; b1 < a1; b1++) A[a1 * 6 + b1] = A[b1 * 6 + a1]; }
                double[] d = solve(A, g);
                if (d == null) return out;
                double step = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]), most = .12;
                double c = step > most ? most / step : 1;
                rel = mul(turn(d[0] * c, d[1] * c, d[2] * c), rel); f *= Math.exp(Math.max(-.15, Math.min(.15, d[3]))); gain += d[4]; bias += d[5];
                if (gain < .2 || gain > 5) { gain = 1; bias = 0; }
                if (step * cf < .02 && Math.abs(d[3]) * iw < .03) break;
            }
        }
        out.pose = new Pose(tidy(mul(rel, k.r)), f); int all = k.pts[0].length / 3; double seen = Math.max(cover(k, out.pose), .05);
        double z = f / f0, dz = f / start.f;
        out.ok = out.ncc > .72 && out.used >= Math.max(30, .1 * all) && z > .4 && z < 14 && dz > .6 && dz < 1.7 && seen > .15;
        return out;
    }

    /** After a fast swing: tries many directions on the tiny copies, then settles from the best few. */
    private Fit search(Pic cur, Pose was) {
        Key[] tries = keys.size() > 1 ? new Key[] {best(was), keys.get(0)} : new Key[] {keys.get(0)}; Fit win = null;
        for (Key k : tries) {
            double span = Math.atan(Math.max(w, h) / 2.0 / was.f) * 2; List<double[]> list = new ArrayList<>(); int m = 5;
            double[] rolls = bad > 0 ? new double[] {0, -.22, .22} : new double[] {0}, zooms = bad > 0 ? new double[] {1, .8, 1.25} : new double[] {1};
            for (double ro : rolls) for (double zo : zooms) for (int i = -m; i <= m; i++) for (int j = -m; j <= m; j++) {
                Pose p = new Pose(mul(turn(span * .11 * j, span * .11 * i, ro), was.r), was.f * zo); double s = match(k, cur, p);
                if (s > .3) list.add(new double[] {s, i, j, ro, zo});
            }
            list.sort((a, b) -> Double.compare(b[0], a[0]));
            for (int c = 0; c < Math.min(4, list.size()); c++) {
                double[] t = list.get(c); Fit f = align(k, cur, new Pose(mul(turn(span * .11 * t[2], span * .11 * t[1], t[3]), was.r), was.f * t[4]), 3);
                if (f.ok && f.ncc > .82 && (win == null || f.ncc > win.ncc)) win = f;
            }
            if (win != null) break;
        }
        return win;
    }

    private double match(Key k, Pic cur, Pose at) {
        int l = 3; double[] pts = k.pts[l], rel = mul(at.r, back(k.r)); int lc = (int) Math.max(0, Math.min(LEVELS - 1, l + Math.round(Math.log(at.f / k.f) / Math.log(2)))), n = 0;
        float[] img = cur.px[lc]; double kf = k.f / (1 << l), cf = at.f / (1 << lc), st = 0, si = 0, stt = 0, sii = 0, sti = 0;
        for (int i = 0; i < pts.length; i += 3) {
            double[] p = apply(rel, (pts[i] - cx(l, w)) / kf, (pts[i + 1] - cx(l, h)) / kf);
            if (p[2] < .05) continue;
            int u = (int) Math.round(cf * p[0] / p[2] + cx(lc, w)), v = (int) Math.round(cf * p[1] / p[2] + cx(lc, h));
            if (u < 0 || v < 0 || u >= cur.w[lc] || v >= cur.h[lc]) continue;
            double t = pts[i + 2], a = img[v * cur.w[lc] + u]; n++; st += t; si += a; stt += t * t; sii += a * a; sti += t * a;
        }
        if (n < 16 || n < pts.length / 3 * .15) return -1;
        return (sti / n - st * si / n / n) / Math.sqrt(Math.max(1e-6, (stt / n - st * st / n / n) * (sii / n - si * si / n / n)));
    }

    /** Keeps a turn a true turn after many small multiplications. */
    private static double[] tidy(double[] r) {
        double a = Math.sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2]); double[] x = {r[0] / a, r[1] / a, r[2] / a};
        double d = x[0] * r[3] + x[1] * r[4] + x[2] * r[5]; double[] y = {r[3] - d * x[0], r[4] - d * x[1], r[5] - d * x[2]}; double b = Math.sqrt(y[0] * y[0] + y[1] * y[1] + y[2] * y[2]);
        for (int i = 0; i < 3; i++) y[i] /= b;
        return new double[] {x[0], x[1], x[2], y[0], y[1], y[2], x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0]};
    }

    static double[] solve(double[] A, double[] g) {
        int n = g.length; double[][] m = new double[n][n + 1];
        for (int i = 0; i < n; i++) { System.arraycopy(A, i * n, m[i], 0, n); m[i][n] = g[i]; }
        for (int i = 0; i < n; i++) {
            int p = i;
            for (int j = i + 1; j < n; j++) if (Math.abs(m[j][i]) > Math.abs(m[p][i])) p = j;
            double[] t = m[i]; m[i] = m[p]; m[p] = t;
            if (Math.abs(m[i][i]) < 1e-9) return null;
            for (int j = i + 1; j < n; j++) { double q = m[j][i] / m[i][i]; for (int c = i; c <= n; c++) m[j][c] -= q * m[i][c]; }
        }
        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) { double s = m[i][n]; for (int j = i + 1; j < n; j++) s -= m[i][j] * x[j]; x[i] = s / m[i][i]; }
        return x;
    }
}
