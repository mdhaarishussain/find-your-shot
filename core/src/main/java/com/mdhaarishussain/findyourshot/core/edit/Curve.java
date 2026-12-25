package com.mdhaarishussain.findyourshot.core.edit;

import java.util.ArrayList;
import java.util.List;

/** A tone curve through a handful of points. It never swings past a point (monotone cubic, Fritsch and Carlson), so a curve that only rises stays that way. */
public final class Curve {
    /** x, y pairs from 0 to 1, sorted by x. */
    public final List<float[]> points = new ArrayList<>();

    public Curve() { points.add(new float[] {0, 0}); points.add(new float[] {1, 1}); }

    public Curve(float... xy) { for (int i = 0; i + 1 < xy.length; i += 2) points.add(new float[] {xy[i], xy[i + 1]}); }

    public Curve copy() { Curve c = new Curve(new float[0]); for (float[] p : points) c.points.add(p.clone()); return c; }

    /** True when it changes nothing. */
    public boolean flat() { if (points.isEmpty()) return true; if (points.get(0)[0] > 1e-4 || points.get(points.size() - 1)[0] < 1 - 1e-4) return false; for (float[] p : points) if (Math.abs(p[0] - p[1]) > 1e-4) return false; return true; }

    public float at(float x) {
        int n = points.size();
        if (n == 0) return x;
        if (x <= points.get(0)[0]) return points.get(0)[1];
        if (x >= points.get(n - 1)[0]) return points.get(n - 1)[1];
        int k = 0;
        while (k < n - 2 && x > points.get(k + 1)[0]) k++;
        float[] a = points.get(k), b = points.get(k + 1); double h = b[0] - a[0], d = (b[1] - a[1]) / h, m0 = slope(k), m1 = slope(k + 1);
        if (d == 0) { m0 = 0; m1 = 0; } else { double s = Math.hypot(m0 / d, m1 / d); if (s > 3) { m0 *= 3 / s; m1 *= 3 / s; } }
        double t = (x - a[0]) / h, u = 1 - t;
        return (float) Math.max(0, Math.min(1, (1 + 2 * t) * u * u * a[1] + t * u * u * h * m0 + t * t * (3 - 2 * t) * b[1] - t * t * u * h * m1));
    }

    private double slope(int i) {
        int n = points.size();
        if (n < 2) return 0;
        if (i == 0) return step(0);
        if (i == n - 1) return step(n - 2);
        double a = step(i - 1), b = step(i);
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }

    private double step(int i) { float[] a = points.get(i), b = points.get(i + 1); return (b[1] - a[1]) / Math.max(1e-4, b[0] - a[0]); }

    /** Adds a point or takes hold of the one that is there already. @return its place in the list */
    public int grab(float x, float y, float reach) {
        int best = -1; float d = reach;
        for (int i = 0; i < points.size(); i++) { float e = Math.abs(points.get(i)[0] - x); if (e < d) { d = e; best = i; } }
        if (best >= 0) return best;
        if (points.size() >= 9) return -1;
        int at = 0; while (at < points.size() && points.get(at)[0] < x) at++;
        points.add(at, new float[] {x, y}); return at;
    }

    /** Moves a point, but never past its neighbours. */
    public void move(int i, float x, float y) {
        float lo = i == 0 ? 0 : points.get(i - 1)[0] + .02f, hi = i == points.size() - 1 ? 1 : points.get(i + 1)[0] - .02f;
        points.set(i, new float[] {Math.max(lo, Math.min(hi, x)), Math.max(0, Math.min(1, y))});
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Curve) || ((Curve) o).points.size() != points.size()) return false;
        for (int i = 0; i < points.size(); i++) if (!java.util.Arrays.equals(points.get(i), ((Curve) o).points.get(i))) return false;
        return true;
    }
    @Override public int hashCode() { int h = 1; for (float[] p : points) h = h * 31 + java.util.Arrays.hashCode(p); return h; }
}
