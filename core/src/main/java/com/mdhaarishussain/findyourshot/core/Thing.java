package com.mdhaarishussain.findyourshot.core;

/** Something the object finder recognised: its name, how sure it is (0 to 1) and where it is. */
public final class Thing {
    public final String name;
    public final double sure;
    public final Box box;

    public Thing(String name, double sure, Box box) { this.name = name; this.sure = sure; this.box = box; }

    @Override public String toString() { return name + String.format(java.util.Locale.ROOT, "(%.2f)", sure) + box; }
}
