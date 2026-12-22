package com.mdhaarishussain.findyourshot.core;

/** One suggested photo: where it is in the scanned picture, what to do and why it works. */
public final class Idea {
    public final Box frame;
    public final String tip, why;

    public Idea(Box frame, String tip, String why) { this.frame = frame; this.tip = tip; this.why = why; }
}
