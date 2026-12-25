package com.mdhaarishussain.findyourshot.core;

/** A phone's camera chip lies on its side. These two steps move between the chip's picture and the upright one people see. */
public final class Upright {
    private Upright() {}

    /**
     * A small upright grey picture from the camera's brightness plane.
     *
     * @param turn degrees clockwise that make the picture upright: 0, 90, 180 or 270
     * @param x0 the part of the plane in use: x0, y0, cw, ch
     */
    public static byte[] small(byte[] plane, int rowStride, int pixelStride, int x0, int y0, int cw, int ch, int turn, int w, int h) {
        boolean side = turn == 90 || turn == 270; double fx = (double) (side ? ch : cw) / w, fy = (double) (side ? cw : ch) / h; int n = Math.max(1, Math.min(4, (int) Math.min(fx, fy))); byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int s = 0;
            for (int b = 0; b < n; b++) for (int a = 0; a < n; a++) {
                int ux = (int) ((x + (a + .5) / n) * fx), uy = (int) ((y + (b + .5) / n) * fy), sx, sy;
                switch (turn) {
                    case 90: sx = uy; sy = ch - 1 - ux; break;
                    case 180: sx = cw - 1 - ux; sy = ch - 1 - uy; break;
                    case 270: sx = cw - 1 - uy; sy = ux; break;
                    default: sx = ux; sy = uy;
                }
                s += plane[(y0 + Math.max(0, Math.min(ch - 1, sy))) * rowStride + (x0 + Math.max(0, Math.min(cw - 1, sx))) * pixelStride] & 255;
            }
            out[y * w + x] = (byte) ((s + n * n / 2) / (n * n));
        }
        return out;
    }

    /** Where an upright part (0 to 1 across the view) lies on the chip's picture, in pixels, kept inside it. Left, top, right, bottom. */
    public static int[] onChip(Box part, int turn, int x0, int y0, int cw, int ch) {
        double a, b, c, d;
        switch (turn) {
            case 90: a = part.y0; b = 1 - part.x1; c = part.y1; d = 1 - part.x0; break;
            case 180: a = 1 - part.x1; b = 1 - part.y1; c = 1 - part.x0; d = 1 - part.y0; break;
            case 270: a = 1 - part.y1; b = part.x0; c = 1 - part.y0; d = part.x1; break;
            default: a = part.x0; b = part.y0; c = part.x1; d = part.y1;
        }
        int l = x0 + (int) Math.round(clamp(a) * cw), t = y0 + (int) Math.round(clamp(b) * ch), r = x0 + (int) Math.round(clamp(c) * cw), o = y0 + (int) Math.round(clamp(d) * ch);
        return new int[] {Math.min(l, x0 + cw - 1), Math.min(t, y0 + ch - 1), Math.max(l + 1, r), Math.max(t + 1, o)};
    }

    /** The other way round: where a part of the chip's whole picture lies in the upright one, 0 to 1. */
    public static Box onUpright(int[] r, int turn, int w, int h) {
        double a = (double) r[0] / w, b = (double) r[1] / h, c = (double) r[2] / w, d = (double) r[3] / h;
        switch (turn) { case 90: return new Box(1 - d, a, 1 - b, c); case 180: return new Box(1 - c, 1 - d, 1 - a, 1 - b); case 270: return new Box(b, 1 - c, d, 1 - a); default: return new Box(a, b, c, d); }
    }

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
}
