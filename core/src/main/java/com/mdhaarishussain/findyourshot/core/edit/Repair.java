package com.mdhaarishussain.findyourshot.core.edit;

/** A small blemish painted over with nearby picture. Places and sizes are shares of the photo as it was taken: x of the width, y of the height, r of the longer side. */
public final class Repair {
    public final float x, y, r;
    /** Where the new picture comes from. */
    public final float fromX, fromY;

    public Repair(float x, float y, float r, float fromX, float fromY) { this.x = x; this.y = y; this.r = r; this.fromX = fromX; this.fromY = fromY; }

    @Override public boolean equals(Object o) { return o instanceof Repair && ((Repair) o).x == x && ((Repair) o).y == y && ((Repair) o).r == r && ((Repair) o).fromX == fromX && ((Repair) o).fromY == fromY; }
    @Override public int hashCode() { return java.util.Objects.hash(x, y, r, fromX, fromY); }
}
