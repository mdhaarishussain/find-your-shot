package com.mdhaarishussain.findyourshot.core.edit;

/** The plain sliders. Each one runs from {@link #least} to 100 and does nothing at 0. */
public enum Dial {
    EXPOSURE(-100), CONTRAST(-100), HIGHLIGHTS(-100), SHADOWS(-100), WHITES(-100), BLACKS(-100),
    WARMTH(-100), TINT(-100), VIBRANCE(-100), SATURATION(-100),
    TEXTURE(-100), CLARITY(-100), HAZE(-100), SHARPEN(0), NOISE(0), COLOUR_NOISE(0), GRAIN(0), GRAIN_SIZE(-100), VIGNETTE(-100);

    public final int least;
    Dial(int least) { this.least = least; }
}
