package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Box;

/** Where each point of the finished photo comes from in the photo as it was taken. All places are 0 to 1 from the top left. */
public final class Warp {
    /** Size of the photo as it was taken, and after its quarter turns. */
    public final int w, h, cw, ch;
    /** Row by row: finished photo (after the cut) to the photo as it was taken, and back. */
    public final double[] toSource, toOutput;
    private final double[] canvas;
    private final Box crop;

    public Warp(Shape s, int w, int h) { this(s, s.crop, w, h); }

    /** @param crop the part to show instead of the one that is kept, for example everything while the cut is being chosen */
    public Warp(Shape s, Box crop, int w, int h) {
        this.w = w; this.h = h; this.crop = crop; boolean side = s.quarter % 2 == 1; cw = side ? h : w; ch = side ? w : h;
        double m = Math.max(cw, ch) / 2.0, a = Math.toRadians(s.tilt), c = Math.cos(a), n = Math.sin(a), kx = s.swing / 100 * .45, ky = -s.rise / 100 * .45;
        double[] middle = {cw / m, 0, -.5 * cw / m, 0, ch / m, -.5 * ch / m, 0, 0, 1};
        double[] level = {c, n, 0, -n, c, 0, 0, 0, 1}, lean = {1, 0, 0, 0, 1, 0, kx, ky, 1};
        double[] back = {m / cw, 0, .5, 0, m / ch, .5, 0, 0, 1}, flip = s.flip ? new double[] {-1, 0, 1, 0, 1, 0, 0, 0, 1} : new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1};
        double[][] turns = {{1, 0, 0, 0, 1, 0, 0, 0, 1}, {0, 1, 0, -1, 0, 1, 0, 0, 1}, {-1, 0, 1, 0, -1, 1, 0, 0, 1}, {0, -1, 1, 1, 0, 0, 0, 0, 1}};
        canvas = Colour.mul(turns[s.quarter], Colour.mul(flip, Colour.mul(back, Colour.mul(lean, Colour.mul(level, middle)))));
        toSource = Colour.mul(canvas, new double[] {crop.w(), 0, crop.x0, 0, crop.h(), crop.y0, 0, 0, 1}); toOutput = Colour.inverse(toSource);
    }

    /** Size of the finished photo in pixels, one for one with the photo it is made from. */
    public int outW() { return Math.max(1, (int) Math.round(cw * crop.w())); }
    public int outH() { return Math.max(1, (int) Math.round(ch * crop.h())); }

    public static double[] map(double[] m, double x, double y) { double z = m[6] * x + m[7] * y + m[8]; return new double[] {(m[0] * x + m[1] * y + m[2]) / z, (m[3] * x + m[4] * y + m[5]) / z}; }
    public double[] source(double x, double y) { return map(toSource, x, y); }
    public double[] output(double x, double y) { return map(toOutput, x, y); }

    /** The part of the source that a part of the finished photo needs, in shares of the source, not yet kept inside it. */
    public Box needs(double x0, double y0, double x1, double y1) {
        double[][] p = {source(x0, y0), source(x1, y0), source(x1, y1), source(x0, y1)}; double a = 9, b = 9, c = -9, d = -9;
        for (double[] q : p) { a = Math.min(a, q[0]); b = Math.min(b, q[1]); c = Math.max(c, q[0]); d = Math.max(d, q[1]); }
        return new Box(a, b, c, d);
    }

    private boolean inside(Box b) {
        for (double[] p : new double[][] {{b.x0, b.y0}, {b.x1, b.y0}, {b.x1, b.y1}, {b.x0, b.y1}}) { double[] q = map(canvas, p[0], p[1]); if (!(q[0] >= -1e-6 && q[0] <= 1 + 1e-6 && q[1] >= -1e-6 && q[1] <= 1 + 1e-6)) return false; }
        return b.x0 >= -1e-6 && b.y0 >= -1e-6 && b.x1 <= 1 + 1e-6 && b.y1 <= 1 + 1e-6;
    }

    /** Can this cut be made without empty corners? */
    public static boolean fits(Shape s, Box crop, int w, int h) { return new Warp(s, crop, w, h).inside(crop); }

    /** The largest cut of the same shape around the same spot that has no empty corners once the photo is tilted or leaned. */
    public static Box fit(Shape s, Box want, int w, int h) {
        Warp t = new Warp(s, want, w, h);
        if (t.inside(want)) return want;
        double cx = want.cx(), cy = want.cy();
        // If the middle itself is outside, walk it towards the middle of the photo first.
        for (int i = 0; i < 40 && !t.inside(new Box(cx - .01, cy - .01, cx + .01, cy + .01)); i++) { cx += (.5 - cx) * .15; cy += (.5 - cy) * .15; }
        double lo = .02, hi = 1; while (lo > 1e-5 && !t.inside(new Box(cx - want.w() / 2 * lo, cy - want.h() / 2 * lo, cx + want.w() / 2 * lo, cy + want.h() / 2 * lo))) lo /= 2;
        for (int i = 0; i < 30; i++) { double k = (lo + hi) / 2, a = want.w() / 2 * k, b = want.h() / 2 * k; if (t.inside(new Box(cx - a, cy - b, cx + a, cy + b))) lo = k; else hi = k; }
        double a = want.w() / 2 * lo, b = want.h() / 2 * lo; return new Box(cx - a, cy - b, cx + a, cy + b);
    }

    public static float[] glsl(double[] m) { return new float[] {(float) m[0], (float) m[3], (float) m[6], (float) m[1], (float) m[4], (float) m[7], (float) m[2], (float) m[5], (float) m[8]}; }
}
