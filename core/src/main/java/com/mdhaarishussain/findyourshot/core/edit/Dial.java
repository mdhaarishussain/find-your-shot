package com.mdhaarishussain.findyourshot.core.edit;

/** The plain sliders. Each one runs from {@link #least} to {@link #most} and does nothing at 0. */
public enum Dial {
    EXPOSURE(-100), CONTRAST(-100), HIGHLIGHTS(-100), SHADOWS(-100), WHITES(-100), BLACKS(-100),
    WARMTH(-100), TINT(-100), VIBRANCE(-100), SATURATION(-100),
    TEXTURE(-100), CLARITY(-100), HAZE(-100), SHARPEN(0), NOISE(0), COLOUR_NOISE(0), GRAIN(0), GRAIN_SIZE(-100, 100, true), VIGNETTE(-100),
    /** How strongly bright lights glow. The ones after it only shape that glow: which lights, how far it reaches, its colour, how much of it is drawn out into streaks and which way they run, in degrees. */
    GLOW(0), GLOW_RANGE(-100, 100, true), GLOW_REACH(-100, 100, true), GLOW_WARMTH(-100, 100, true), STREAKS(0, 100, true), STREAK_ANGLE(-90, 90, true);

    public final int least, most;
    /** Says what something is like and not how much of it there is, so it stays as it is when a finish is turned up or down. */
    final boolean kind;
    Dial(int least) { this(least, 100, false); }
    Dial(int least, int most, boolean kind) { this.least = least; this.most = most; this.kind = kind; }
}
