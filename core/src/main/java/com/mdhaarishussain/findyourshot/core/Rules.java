package com.mdhaarishussain.findyourshot.core;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What a photographer checks in a frame: is there one clear subject, is it placed well, is anything cut in half. */
public final class Rules {
    private static final Map<String, Double> LIFE = new HashMap<>();
    private static final Set<String> DULL = new HashSet<>(Arrays.asList("chair", "dining_table", "tv", "refrigerator", "microwave", "oven", "sink", "toilet", "traffic_light", "parking_meter", "car", "truck", "keyboard", "mouse",
        "remote", "handbag", "backpack"));
    static {
        for (String s : "person cat dog horse elephant bear zebra giraffe".split(" ")) LIFE.put(s, 3.);
        for (String s : "cow bird sheep".split(" ")) LIFE.put(s, 2.5);
    }

    public final Thing subject;
    /** The subject together with others of its kind right beside it, or null when there is no subject. */
    public final Box group;
    public final int inGroup;
    final double[] score;

    static boolean alive(String name) { return LIFE.containsKey(name); }

    Rules(List<Box> frames, List<Thing> things, int w, int h) {
        double all = (double) w * h; Thing s = null; double top = 0;
        for (Thing t : things) {
            double a = t.box.area() / all;
            if (a < .004) continue;
            double v = LIFE.getOrDefault(t.name, DULL.contains(t.name) ? .6 : 1.) * t.sure * Math.pow(a, .35);
            if (s == null || v > top) { s = t; top = v; }
        }
        subject = s; Box g = null; int n = 0;
        if (s != null) {
            g = s.box; double gap = (alive(s.name) ? .5 : .35) * Math.max(g.w(), .05 * w), sh = s.box.h();
            for (int k = 0; k < 3; k++) {
                n = 0;
                for (Thing t : things) {
                    double th = t.box.h();
                    if (!t.name.equals(s.name) || th < .45 * sh || th >= 2.2 * sh) continue;
                    if (t.box.x0 < g.x1 + gap && t.box.x1 > g.x0 - gap && t.box.y0 < g.y1 && t.box.y1 > g.y0) {
                        g = new Box(Math.min(g.x0, t.box.x0), Math.min(g.y0, t.box.y0), Math.max(g.x1, t.box.x1), Math.max(g.y1, t.box.y1)); n++;
                    }
                }
            }
        }
        group = g; inGroup = n; score = new double[frames.size()];
        for (int k = 0; k < score.length; k++) {
            Box f = frames.get(k); double q = 0;
            for (Thing t : things) {
                double a = t.box.area();
                if (a <= .004 * all) continue;
                double in = t.box.overlap(f) / a;
                if (in > .04 && in < .96) q -= .35 * Math.min(1, 2 * Math.min(in, 1 - in) + .3) * (alive(t.name) ? 2.4 : 1) * Math.min(1, a / all * 12);
            }
            if (g != null) {
                double ux = (g.cx() - f.x0) / f.w(), uy = (g.cy() - f.y0) / f.h(), in = g.overlap(f) / g.area(); q += 1.2 * in;
                double tx = near(ux, 1 / 3., .5, 2 / 3.), ty = near(uy, .4, .5, .6);
                q += .8 * Math.exp(-(ux - tx) * (ux - tx) / (2 * .07 * .07)) + .4 * Math.exp(-(uy - ty) * (uy - ty) / (2 * .1 * .1));
                double fill = Math.log(Math.max(Math.max(g.w() / f.w(), g.h() / f.h()), 1e-3) / .62); q += .9 * Math.exp(-fill * fill / (2 * .45 * .45));
                if (in > .9) {
                    double side = Math.min(g.x0 - f.x0, f.x1 - g.x1) / f.w(), above = (g.y0 - f.y0) / f.h();
                    q -= .6 * Math.max(0, .04 - side) / .04; q -= .4 * Math.max(0, .05 - above) / .05;
                }
            }
            score[k] = q;
        }
    }

    private static double near(double v, double... to) {
        double b = to[0];
        for (double t : to) if (Math.abs(v - t) < Math.abs(v - b)) b = t;
        return b;
    }
}
