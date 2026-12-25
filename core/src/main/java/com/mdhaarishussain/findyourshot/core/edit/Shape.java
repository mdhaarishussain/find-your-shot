package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Box;

/** How the photo is turned, straightened, leaned and cut. */
public final class Shape {
    /** Quarter turns clockwise, 0 to 3. */
    public int quarter;
    public boolean flip;
    /** Degrees clockwise that the picture is turned to make it level, -45 to 45. */
    public float tilt;
    /** Perspective from -100 to 100: rise straightens walls that fall backwards, swing does the same from side to side. */
    public float rise, swing;
    /** The part that is kept, 0 to 1 across the turned photo. */
    public Box crop = new Box(0, 0, 1, 1);

    public Shape copy() { Shape s = new Shape(); s.quarter = quarter; s.flip = flip; s.tilt = tilt; s.rise = rise; s.swing = swing; s.crop = crop; return s; }

    /** A plain cut out of an upright photo, then turned clockwise by this many quarters. */
    public static Shape of(Box part, int quarters) {
        Shape s = new Shape(); s.quarter = Math.floorMod(quarters, 4); Box b = part; for (int i = 0; i < s.quarter; i++) b = new Box(1 - b.y1, b.x0, 1 - b.y0, b.x1);
        s.crop = new Box(Math.max(0, b.x0), Math.max(0, b.y0), Math.min(1, b.x1), Math.min(1, b.y1)); return s;
    }

    /** Turns the photo as it is seen a quarter clockwise. The same part stays in the cut, and walls that were made upright stay upright. */
    public void turn() { Box c = crop; quarter = (quarter + (flip ? 3 : 1)) % 4; float r = rise; rise = 0 - swing; swing = r; crop = new Box(1 - c.y1, c.x0, 1 - c.y0, c.x1); }

    /** Mirrors the photo as it is seen, left to right. */
    public void mirror() { Box c = crop; flip = !flip; tilt = 0 - tilt; swing = 0 - swing; crop = new Box(1 - c.x1, c.y0, 1 - c.x0, c.y1); }

    public boolean whole() { return crop.x0 <= 1e-6 && crop.y0 <= 1e-6 && crop.x1 >= 1 - 1e-6 && crop.y1 >= 1 - 1e-6; }
    public boolean untouched() { return quarter == 0 && !flip && tilt == 0 && rise == 0 && swing == 0 && whole(); }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Shape)) return false;
        Shape s = (Shape) o;
        return quarter == s.quarter && flip == s.flip && tilt == s.tilt && rise == s.rise && swing == s.swing && crop.x0 == s.crop.x0 && crop.y0 == s.crop.y0 && crop.x1 == s.crop.x1 && crop.y1 == s.crop.y1;
    }
    @Override public int hashCode() { return java.util.Objects.hash(quarter, flip, tilt, rise, swing, crop.x0, crop.y0, crop.x1, crop.y1); }
}
