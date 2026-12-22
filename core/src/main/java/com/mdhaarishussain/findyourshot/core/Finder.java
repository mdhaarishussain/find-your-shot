package com.mdhaarishussain.findyourshot.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Picks the photo inside a scene without the internet: a model trained on people's crop ratings, plus the rules above. */
public final class Finder {
    /** Below this rating the scene as a whole is a weak one. Set on 28 test scenes, then checked on 37 others. */
    public static final double WORTH = 4.835;
    public static final int THINGS_SIDE = 416, SCAN_SIDE = 640;

    /** The three models, run by whatever engine the app has. */
    public interface Models {
        /** @param boxes four numbers a frame, in input pixels. @return one score a frame. */
        float[] crops(float[] picture, int w, int h, float[] boxes);
        float[] things(float[] picture, int side);
        float rating(float[] picture);
    }

    public static final class Result {
        /** Best first; each one clearly different from those before it. Coordinates are in the picture given to find(). */
        public final List<Idea> ideas;
        public final List<Thing> things;
        public final double rating;
        public final boolean worth;
        public final int compared;

        Result(List<Idea> ideas, List<Thing> things, double rating, int compared) {
            this.ideas = ideas; this.things = things; this.rating = rating; this.worth = rating >= WORTH; this.compared = compared;
        }
    }

    private Finder() {}

    public static Result find(Rgb full, Models m) {
        Rgb p = full.fit(SCAN_SIDE); Frames fr = new Frames(p.w, p.h); int n = fr.boxes.size();
        int[] s = p.cropSize(); float[] b = new float[n * 4]; double sx = (double) s[0] / p.w, sy = (double) s[1] / p.h;
        for (int i = 0; i < n; i++) {
            Box f = fr.boxes.get(i); b[i * 4] = (float) (f.x0 * sx); b[i * 4 + 1] = (float) (f.y0 * sy); b[i * 4 + 2] = (float) (f.x1 * sx); b[i * 4 + 3] = (float) (f.y1 * sy);
        }
        float[] crops = m.crops(p.cropInput(s[0], s[1]), s[0], s[1], b);
        List<Thing> things = Things.read(m.things(p.thingsInput(THINGS_SIDE), THINGS_SIDE), THINGS_SIDE, p.w, p.h, .35);
        return rank(fr, crops, things, m.rating(p.ratingInput()), p.w, p.h, (double) full.w / p.w, (double) full.h / p.h);
    }

    static Result rank(Frames fr, float[] crops, List<Thing> things, double rating, int w, int h, double ux, double uy) {
        int n = fr.boxes.size(); Rules rules = new Rules(fr.boxes, things, w, h); double[] v = total(fr, crops, rules, w, h);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) order.add(i);
        Collections.sort(order, (a, c) -> Double.compare(v[c], v[a]));
        List<Integer> kept = new ArrayList<>();
        for (int i : order) {
            boolean fresh = true;
            for (int k : kept) if (fr.boxes.get(i).iou(fr.boxes.get(k)) > .45) { fresh = false; break; }
            if (fresh) kept.add(i);
            if (kept.size() == 4) break;
        }
        // The subject has been shown by then, so the further ideas lean more on what people rated highly.
        if (kept.size() > 2) kept.subList(1, kept.size()).sort((x, y) -> Double.compare(v[y] + crops[y], v[x] + crops[x]));
        List<Idea> ideas = new ArrayList<>();
        for (int i : kept) { Box f = fr.boxes.get(i); String[] t = Tips.offline(f, rules, things, w, h, n); ideas.add(new Idea(f.scaled(ux, uy), t[0], t[1])); }
        return new Result(ideas, things, rating, n);
    }

    /** People's-rating score (mostly judged against frames of the same shape and size), plus the rules, minus a pull to a middle size. */
    static double[] total(Frames fr, float[] crops, Rules rules, int w, int h) {
        final double wRules = 1.2, wLocal = .8, wSize = 1.2, middle = .4;
        int n = crops.length; double[] g = new double[n];
        for (int i = 0; i < n; i++) g[i] = crops[i];
        double[] all = stats(g, null, 0); double[] v = new double[n];
        double[][] fam = new double[fr.families][];
        for (int k = 0; k < fr.families; k++) fam[k] = stats(g, fr.family, k);
        double[] rs = rules.group == null ? null : stats(rules.score, null, 0);
        for (int i = 0; i < n; i++) {
            double[] f = fam[fr.family.get(i)];
            v[i] = wLocal * (g[i] - f[0]) / (f[1] + .15 * all[1] + 1e-6) + (1 - wLocal) * (g[i] - all[0]) / (all[1] + 1e-6);
            if (rs != null) v[i] += wRules * (rules.score[i] - rs[0]) / (rs[1] + 1e-6);
            double size = Math.log(fr.boxes.get(i).area() / ((double) w * h) / middle); v[i] -= wSize * size * size;
        }
        return v;
    }

    private static double[] stats(double[] v, List<Integer> fam, int k) {
        double s = 0, q = 0; int n = 0;
        for (int i = 0; i < v.length; i++) if (fam == null || fam.get(i) == k) { s += v[i]; n++; }
        double m = s / Math.max(1, n);
        for (int i = 0; i < v.length; i++) if (fam == null || fam.get(i) == k) q += (v[i] - m) * (v[i] - m);
        return new double[] {m, Math.sqrt(q / Math.max(1, n))};
    }
}
