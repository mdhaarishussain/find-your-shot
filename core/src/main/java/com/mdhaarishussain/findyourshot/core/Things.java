package com.mdhaarishussain.findyourshot.core;

import java.util.ArrayList;
import java.util.List;

/** Turns the object finder's raw numbers into a list of named things. */
public final class Things {
    static final String[] NAMES = ("person bicycle car motorcycle airplane bus train truck boat traffic_light fire_hydrant stop_sign parking_meter bench bird cat dog horse sheep cow elephant bear zebra giraffe "
        + "backpack umbrella handbag tie suitcase frisbee skis snowboard sports_ball kite baseball_bat baseball_glove skateboard surfboard tennis_racket bottle wine_glass cup fork knife spoon bowl banana apple sandwich "
        + "orange broccoli carrot hot_dog pizza donut cake chair couch potted_plant bed dining_table toilet tv laptop mouse remote keyboard cell_phone microwave oven toaster sink refrigerator book clock vase scissors "
        + "teddy_bear hair_drier toothbrush").split(" ");

    private Things() {}

    /** @param o rows of 85 numbers: x, y, w, h, objectness, then one score a class. */
    public static List<Thing> read(float[] o, int side, int w, int h, double least) {
        double r = Math.min((double) side / h, (double) side / w);
        List<double[]> found = new ArrayList<>(); int row = 0;
        for (int step : new int[] {8, 16, 32}) {
            int n = side / step;
            for (int gy = 0; gy < n; gy++) for (int gx = 0; gx < n; gx++, row++) {
                int i = row * 85, best = 0;
                for (int c = 1; c < 80; c++) if (o[i + 5 + c] > o[i + 5 + best]) best = c;
                double sure = o[i + 4] * o[i + 5 + best];
                if (sure <= least) continue;
                double cx = (o[i] + gx) * step, cy = (o[i + 1] + gy) * step, bw = Math.exp(o[i + 2]) * step, bh = Math.exp(o[i + 3]) * step;
                found.add(new double[] {sure, best, (cx - bw / 2) / r, (cy - bh / 2) / r, (cx + bw / 2) / r, (cy + bh / 2) / r});
            }
        }
        found.sort((a, b) -> Double.compare(b[0], a[0]));
        List<Thing> out = new ArrayList<>();
        for (double[] f : found) {
            Box b = new Box(Math.max(0, f[2]), Math.max(0, f[3]), Math.min(w, f[4]), Math.min(h, f[5]));
            if (b.w() <= 0 || b.h() <= 0) continue;
            String name = NAMES[(int) f[1]]; boolean twin = false;
            for (Thing t : out) if (t.name.equals(name) && t.box.iou(b) > .45) { twin = true; break; }
            if (!twin) out.add(new Thing(name, f[0], b));
        }
        return out;
    }
}
