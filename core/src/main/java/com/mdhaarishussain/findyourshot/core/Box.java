package com.mdhaarishussain.findyourshot.core;

/** A rectangle in picture pixels: left, top, right, bottom. */
public final class Box {
    public final double x0, y0, x1, y1;

    public Box(double x0, double y0, double x1, double y1) {
        this.x0 = x0; this.y0 = y0; this.x1 = x1; this.y1 = y1;
    }

    public double w() { return x1 - x0; }
    public double h() { return y1 - y0; }
    public double cx() { return (x0 + x1) / 2; }
    public double cy() { return (y0 + y1) / 2; }
    public double area() { return Math.max(0, w()) * Math.max(0, h()); }

    /** How much of this box and the other one lie on top of each other, in square pixels. */
    public double overlap(Box o) {
        double ix = Math.max(0, Math.min(x1, o.x1) - Math.max(x0, o.x0));
        double iy = Math.max(0, Math.min(y1, o.y1) - Math.max(y0, o.y0));
        return ix * iy;
    }

    public double iou(Box o) {
        double i = overlap(o), u = area() + o.area() - i;
        return u <= 0 ? 0 : i / u;
    }

    public Box scaled(double sx, double sy) { return new Box(x0 * sx, y0 * sy, x1 * sx, y1 * sy); }

    @Override public String toString() { return String.format(java.util.Locale.ROOT, "[%.1f %.1f %.1f %.1f]", x0, y0, x1, y1); }
}
