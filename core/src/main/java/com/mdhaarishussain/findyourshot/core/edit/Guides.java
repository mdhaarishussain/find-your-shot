package com.mdhaarishussain.findyourshot.core.edit;

import java.util.ArrayList;
import java.util.List;

/** The lines that help to place things in a frame. Every line is x, y, x, y ... from 0 to 1 across the frame. */
public final class Guides {
    public enum Kind { NONE, THIRDS, GOLDEN, SPIRAL, DIAGONALS, CENTRE }
    /** The golden ratio's smaller part: .382 of a side. */
    public static final double SMALL = 1 - 1 / ((1 + Math.sqrt(5)) / 2);

    private Guides() {}

    /** @param turn which corner the spiral winds into, 0 to 3 @param wide width over height of the frame */
    public static List<float[]> lines(Kind k, int turn, double wide) {
        List<float[]> o = new ArrayList<>();
        switch (k) {
            case THIRDS: grid(o, 1 / 3.); break;
            case GOLDEN: grid(o, SMALL); break;
            case CENTRE: line(o, .5, 0, .5, 1); line(o, 0, .5, 1, .5); break;
            case DIAGONALS:
                // From each corner at 45 degrees, plus the two long ones. That is where the eye travels in a frame.
                line(o, 0, 0, 1, 1); line(o, 1, 0, 0, 1);
                double a = Math.min(1, 1 / wide), b = Math.min(1, wide); line(o, 0, 0, a, b); line(o, 1, 0, 1 - a, b); line(o, 0, 1, a, 1 - b); line(o, 1, 1, 1 - a, 1 - b); break;
            case SPIRAL: spiral(o, turn, wide); break;
            default:
        }
        return o;
    }

    /** Where the spiral ends, x and y. A good place for the subject. */
    public static float[] eye(int turn, double wide) { float[] e = {(float) (1 - .27639320225), .27639320225f}; return place(e[0], 1 - e[1], turn, wide); }

    private static void grid(List<float[]> o, double t) { line(o, t, 0, t, 1); line(o, 1 - t, 0, 1 - t, 1); line(o, 0, t, 1, t); line(o, 0, 1 - t, 1, 1 - t); }
    private static void line(List<float[]> o, double a, double b, double c, double d) { o.add(new float[] {(float) a, (float) b, (float) c, (float) d}); }

    /** Quarter circles in ever smaller squares, stretched to the frame. Drawn for a lying golden rectangle that winds into the lower right, then turned to the wanted corner. */
    private static void spiral(List<float[]> o, int turn, double wide) {
        double x0 = 0, y0 = 0, x1 = (1 + Math.sqrt(5)) / 2, y1 = 1, w = x1; List<Float> p = new ArrayList<>();
        for (int k = 0; k < 9; k++) {
            double s, cx, cy, a;
            switch (k % 4) {
                case 0: s = y1 - y0; cx = x0 + s; cy = y1; a = Math.PI; x0 += s; break;          // square on the left, arc from lower left to top
                case 1: s = x1 - x0; cx = x0; cy = y0 + s; a = 1.5 * Math.PI; y0 += s; break;    // on top
                case 2: s = y1 - y0; cx = x1 - s; cy = y0; a = 0; x1 -= s; break;                // on the right
                default: s = x1 - x0; cx = x1; cy = y1 - s; a = .5 * Math.PI; y1 -= s;           // at the bottom
            }
            for (int i = k == 0 ? 0 : 1; i <= 12; i++) { double t = a + i / 12. * Math.PI / 2; float[] q = place((cx + s * Math.cos(t)) / w, cy + s * Math.sin(t), turn, wide); p.add(q[0]); p.add(q[1]); }
        }
        float[] l = new float[p.size()]; for (int i = 0; i < l.length; i++) l[i] = p.get(i);
        o.add(l);
    }

    private static float[] place(double x, double y, int turn, double wide) {
        if (wide < 1) { double t = x; x = y; y = t; }
        if ((turn & 1) == 1) x = 1 - x;
        if ((turn & 2) == 2) y = 1 - y;
        return new float[] {(float) x, (float) y};
    }
}
