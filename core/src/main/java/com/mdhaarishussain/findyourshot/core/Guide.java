package com.mdhaarishussain.findyourshot.core;

/** Turns "the frame is over there" into what to show: where to draw it, which way to turn, how far to zoom, and when it fits. */
public final class Guide {
    /** What the camera screen needs for one picture. Positions run from 0 to 1 across the view. */
    public static final class Look {
        /** The four corners, clockwise from the top left of the photo: x, y, x, y ... */
        public final double[] corners = new double[8];
        /** The part of the view the photo takes, level with the view. */
        public Box part;
        /** Quarter turns that make the photo upright: 0 when the phone is held as it was at the scan. */
        public int quarter;
        /** Offset of the photo's centre from the view's centre, -1 to 1 at the edges. */
        public double right, down;
        /** How much of the view the photo spans, 1 when it touches two edges. */
        public double fill;
        /** Multiply the current zoom by this to bring the photo to the edges without losing a corner. */
        public double zoomBy = 1;
        public boolean inView, fits;
        /** Unit direction to the photo, for the arrow when it is out of view. */
        public double wayX, wayY;
        public String say = "";
    }

    private static final double EDGE = .94;
    private final Box frame; private final int w, h; private boolean fitted;

    /** @param frame the photo inside the scanned picture, in the tracker's small-picture pixels */
    public Guide(Box frame, int w, int h) { this.frame = frame; this.w = w; this.h = h; }

    public Look look(Tracker t, boolean zoomAtEnd) {
        Look o = new Look(); double[] way = t.way(frame.cx(), frame.cy()); o.wayX = way[0]; o.wayY = way[1];
        double[] c = t.map(frame.cx(), frame.cy()); double[] xs = {frame.x0, frame.x1, frame.x1, frame.x0}, ys = {frame.y0, frame.y0, frame.y1, frame.y1}; double[][] p = new double[4][]; boolean all = c != null;
        for (int i = 0; i < 4; i++) { p[i] = t.map(xs[i], ys[i]); all &= p[i] != null; }
        if (!all) { o.say = turn(o.wayX * 2, o.wayY * 2); fitted = false; return o; }
        double far = 0;
        for (int i = 0; i < 4; i++) {
            o.corners[i * 2] = (p[i][0] + .5) / w; o.corners[i * 2 + 1] = (p[i][1] + .5) / h;
            far = Math.max(far, Math.max(Math.abs(o.corners[i * 2] - .5), Math.abs(o.corners[i * 2 + 1] - .5)) * 2);
        }
        double tx = p[1][0] - p[0][0] + p[2][0] - p[3][0], ty = p[1][1] - p[0][1] + p[2][1] - p[3][1]; int q = (int) Math.round(Math.atan2(ty, tx) / (Math.PI / 2)); o.quarter = Math.floorMod(q, 4);
        double wide = (Math.hypot(p[1][0] - p[0][0], p[1][1] - p[0][1]) + Math.hypot(p[2][0] - p[3][0], p[2][1] - p[3][1])) / 2, tall = (Math.hypot(p[3][0] - p[0][0], p[3][1] - p[0][1]) + Math.hypot(p[2][0] - p[1][0], p[2][1] - p[1][1])) / 2;
        if (o.quarter % 2 == 1) { double s = wide; wide = tall; tall = s; }
        double cx = (c[0] + .5) / w, cy = (c[1] + .5) / h, hw = wide / w / 2, hh = tall / h / 2; o.part = new Box(cx - hw, cy - hh, cx + hw, cy + hh);
        o.right = cx * 2 - 1; o.down = cy * 2 - 1; o.fill = Math.max(hw, hh) * 2; o.inView = Math.abs(o.right) < 1 && Math.abs(o.down) < 1; o.zoomBy = Math.max(.2, Math.min(5, EDGE / Math.max(.05, far)));
        double near = fitted ? .13 : .075, full = fitted ? .74 : .82;
        o.fits = fitted = Math.abs(o.right) < near && Math.abs(o.down) < near && (o.fill > full || zoomAtEnd) && far < 1.12;
        o.say = o.fits ? "That's it" : Math.abs(o.right) < near && Math.abs(o.down) < near ? "Hold still" : turn(across(o.quarter, o.right, o.down), across(o.quarter + 1, o.right, o.down));
        return o;
    }

    /** Offset along the photo's own top edge, so that the words still fit the world when the phone is held sideways. */
    private static double across(int quarter, double right, double down) {
        switch (Math.floorMod(quarter, 4)) { case 1: return down; case 2: return -right; case 3: return -down; default: return right; }
    }

    private static String turn(double right, double down) {
        boolean side = Math.abs(right) >= Math.abs(down); double by = side ? Math.abs(right) : Math.abs(down); String way = side ? (right > 0 ? "right" : "left") : (down > 0 ? "down" : "up");
        return by < .3 ? "A touch " + way : (side ? "Turn " : "Tilt ") + way;
    }
}
