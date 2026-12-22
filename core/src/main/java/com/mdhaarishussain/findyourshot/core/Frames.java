package com.mdhaarishussain.findyourshot.core;

import java.util.ArrayList;
import java.util.List;

/** Every frame the app considers in a scene: three shapes, seven sizes, slid across the picture in small steps. */
public final class Frames {
    static final int[][] SHAPES = {{4, 3}, {3, 4}, {1, 1}};
    static final double[] SIZES = {.9, .8, .7, .6, .5, .4, .36};
    public final List<Box> boxes = new ArrayList<>();
    /** Frames of the same shape and size share a number. */
    final List<Integer> family = new ArrayList<>();
    int families;

    public Frames(int w, int h) {
        double st = .05;
        for (int[] s : SHAPES) {
            double full = Math.min((double) w / s[0], (double) h / s[1]);
            for (double z : SIZES) {
                double cw = s[0] * full * z, ch = s[1] * full * z;
                if (cw * ch < .10 * w * h) continue;
                int nx = Math.max(1, (int) Math.rint((w - cw) / (w * st)) + 1), ny = Math.max(1, (int) Math.rint((h - ch) / (h * st)) + 1);
                for (int i = 0; i < nx; i++) for (int j = 0; j < ny; j++) {
                    double x = nx == 1 ? 0 : (w - cw) * i / (nx - 1), y = ny == 1 ? 0 : (h - ch) * j / (ny - 1);
                    boxes.add(new Box(x, y, x + cw, y + ch)); family.add(families);
                }
                families++;
            }
        }
    }
}
