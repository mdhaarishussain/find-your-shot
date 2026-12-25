package com.mdhaarishussain.findyourshot.core.edit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A change to one part of the photo. Places are 0 to 1 across the photo as it was taken, so a spot stays on its subject when the photo is cut or turned. */
public final class Spot {
    public enum Kind { POINT, ROUND, LINE, BRUSH, SUBJECT }
    /** What can be changed in a spot, in this order in {@link #by}. */
    public enum Does { LIGHT, CONTRAST, HIGHLIGHTS, SHADOWS, WARMTH, TINT, COLOUR, CLARITY, GLOW, HAZE }
    /** The graphics side has room for this many. */
    public static final int MOST = 8;

    public Kind kind = Kind.POINT;
    /** Middle of a point or circle, or the start of a straight blend, where it works fully. */
    public float x = .5f, y = .5f;
    /** Half width and half height of a circle, in shares of the photo's longer side. A point uses only rx. */
    public float rx = .25f, ry = .25f;
    /** Degrees clockwise that a circle is turned. */
    public float turn;
    /** The end of a straight blend, where it does nothing any more. */
    public float x2 = .5f, y2 = .7f;
    /** 0 for a hard edge, 1 for a soft one. */
    public float soft = .6f;
    /** Point only: how far from the picked colour still counts, 0 to 1. */
    public float reach = .5f;
    /** Point only: the picked colour in Oklab. */
    public float[] colour = {.5f, 0, 0};
    /** Works on everything but the spot. */
    public boolean outside;
    /** Brought by an idea and not touched by the person since, so the next idea may take it away again. */
    public boolean made;
    public float[] by = new float[Does.values().length];
    public List<Stroke> strokes = new ArrayList<>();
    /** Subject only: the box the subject was looked for in, 0 to 1 across the photo. */
    public float[] box;

    public static final class Stroke {
        /** x, y, x, y ... and the brush's radius as a share of the longer side. */
        public final List<Float> path = new ArrayList<>();
        public float r = .05f;
        public boolean erase;
        public Stroke copy() { Stroke s = new Stroke(); s.path.addAll(path); s.r = r; s.erase = erase; return s; }
        @Override public boolean equals(Object o) { return o instanceof Stroke && ((Stroke) o).r == r && ((Stroke) o).erase == erase && ((Stroke) o).path.equals(path); }
        @Override public int hashCode() { return path.hashCode() * 31 + Float.hashCode(r); }
    }

    public Spot copy() {
        Spot s = new Spot(); s.kind = kind; s.x = x; s.y = y; s.rx = rx; s.ry = ry; s.turn = turn; s.x2 = x2; s.y2 = y2; s.soft = soft; s.reach = reach; s.colour = colour.clone(); s.outside = outside; s.made = made; s.by = by.clone(); s.box = box == null ? null : box.clone();
        for (Stroke k : strokes) s.strokes.add(k.copy());
        return s;
    }

    /** The same spot for the photo as it was taken, when this one was placed on the finished photo. */
    public Spot onto(Warp w) {
        Spot s = copy(); double[] p = w.source(x, y), q; s.x = (float) p[0]; s.y = (float) p[1];
        if (kind == Kind.LINE) { q = w.source(x2, y2); s.x2 = (float) q[0]; s.y2 = (float) q[1]; }
        double from = Math.max(w.outW(), w.outH()), to = Math.max(w.w, w.h), t = Math.toRadians(turn), k = .05; q = w.source(x + k * Math.cos(t) * from / w.outW(), y + k * Math.sin(t) * from / w.outH());
        double dx = (q[0] - p[0]) * w.w / to, dy = (q[1] - p[1]) * w.h / to, far = Math.hypot(dx, dy) / k; s.turn = (float) Math.toDegrees(Math.atan2(dy, dx)); s.rx = (float) (rx * far); s.ry = (float) (ry * far);
        if (box != null) { com.mdhaarishussain.findyourshot.core.Box b = w.needs(box[0], box[1], box[2], box[3]); s.box = new float[] {(float) Math.max(0, b.x0), (float) Math.max(0, b.y0), (float) Math.min(1, b.x1), (float) Math.min(1, b.y1)}; }
        return s;
    }

    /** Needs a drawn mask, not only numbers. */
    public boolean drawn() { return kind == Kind.BRUSH || kind == Kind.SUBJECT; }
    /** True when both have the same drawn mask. */
    public boolean sameMask(Spot o) { return o != null && kind == o.kind && strokes.equals(o.strokes) && Arrays.equals(box, o.box); }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Spot)) return false;
        Spot s = (Spot) o;
        return sameMask(s) && x == s.x && y == s.y && rx == s.rx && ry == s.ry && turn == s.turn && x2 == s.x2 && y2 == s.y2 && soft == s.soft && reach == s.reach && outside == s.outside && made == s.made && Arrays.equals(colour, s.colour) && Arrays.equals(by, s.by);
    }
    @Override public int hashCode() { return java.util.Objects.hash(kind, x, y, rx, ry, turn, x2, y2, soft, reach, outside, Arrays.hashCode(by), strokes); }
}
