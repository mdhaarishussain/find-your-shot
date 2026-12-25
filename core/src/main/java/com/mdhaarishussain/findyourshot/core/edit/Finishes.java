package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Box;
import com.mdhaarishussain.findyourshot.core.Rgb;
import com.mdhaarishussain.findyourshot.core.Thing;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Suggests how to finish a photo. It measures a small copy the way a careful person would look at it (is it dark, flat, hazy, tinted, who is in it),
 * corrects only what is off, looks at its own result and corrects again. The first idea is always this quiet correction. The ideas after it
 * change the mood, and only moods that suit the scene are offered. How often people would pick each idea over the untouched photo is in docs/test-results.md.
 */
public final class Finishes {
    private Finishes() {}

    static final int SIDE = 200;
    private static final Set<String> ALIVE = Set.of("person", "cat", "dog", "horse", "bird", "sheep", "cow", "elephant", "bear", "zebra", "giraffe");
    private static final Set<String> FOOD = Set.of("banana", "apple", "sandwich", "orange", "broccoli", "carrot", "hot_dog", "pizza", "donut", "cake", "bowl", "wine_glass", "cup");

    /** What a small copy shows. Brightness and colour are judged the way eyes judge them. */
    static final class Seen {
        final int w, h, n; final float[] light, strong, hue, a, b; final Maps maps;
        /** Average brightness, and how far it spreads around that. */
        float mean, spread;
        /** Share of the photo that is plain white, plain black, and very bright without being white. */
        float burnt, drowned, bright;
        /** How much is going on in the very bright parts. Next to nothing in a flat white sky, which only gets dirty when it is made darker. */
        float cloud;
        /** Average strength of colour, leaving out what is nearly black. */
        float colour;
        /** The tint that lies over everything grey, and how sure that is, 0 to 1. */
        float castA, castB, castSure;
        float haze;
        /** Share of the photo that is blue sky or water, leaves, or a glowing warm sky. */
        float blue, green, glow, sky, fall;
        /** Share of the photo where nothing happens at all, like the paper behind a thing in a studio. */
        float empty;
        /** Brightness of who or what the photo is about, and of the rest. Both 0 when nothing stands out. */
        float who, rest, whoShare; String name; boolean many; Box box; double sure;
        private final float[] sorted;

        Seen(Rgb s, List<Thing> things) {
            w = s.w; h = s.h; n = w * h; light = new float[n]; strong = new float[n]; hue = new float[n]; a = new float[n]; b = new float[n]; maps = new Maps(s); float[] lab = new float[3], t = new float[256];
            for (int i = 0; i < 256; i++) t[i] = Colour.toLinear(i / 255f);
            double sum = 0, two = 0, c = 0, cn = 0;
            for (int i = 0; i < n; i++) {
                int r = s.px[i * 3] & 255, g = s.px[i * 3 + 1] & 255, l = s.px[i * 3 + 2] & 255; light[i] = Colour.light(Colour.luma(t[r], t[g], t[l])); Colour.toLab(t[r], t[g], t[l], lab);
                a[i] = lab[1]; b[i] = lab[2]; strong[i] = (float) Math.hypot(lab[1], lab[2]); hue[i] = (float) ((Math.toDegrees(Math.atan2(lab[2], lab[1])) + 360) % 360);
                sum += light[i]; two += light[i] * light[i]; if (Math.min(r, Math.min(g, l)) >= 251) burnt++; if (light[i] < .07f) drowned++; if (light[i] > .88f) bright++;
                if (light[i] > .12f) { c += strong[i]; cn++; }
                if (hue[i] > 205 && hue[i] < 285 && strong[i] > .035f && light[i] > .3f) blue++; if (hue[i] > 98 && hue[i] < 160 && strong[i] > .04f) green++;
            }
            mean = (float) (sum / n); spread = (float) Math.sqrt(Math.max(0, two / n - mean * mean)); burnt /= n; drowned /= n; bright /= n; blue /= n; green /= n; colour = (float) (c / Math.max(1, cn));
            double d = 0; int k = 0; for (int i = 0; i < n - 2 * w - 2; i++) if (light[i] > .85f && light[i] < .985f) { d += Math.abs(light[i] - light[i + 2]) + Math.abs(light[i] - light[i + 2 * w]); k++; } cloud = k < n / 200 ? 0 : (float) (d / k / 2);
            sorted = light.clone(); Arrays.sort(sorted); cast(); subject(things); glow(); haze();
        }

        float at(double share) { return sorted[(int) Math.max(0, Math.min(n - 1, share * (n - 1)))]; }

        /** Greys show the colour of the light, because nothing else gives them one. */
        private void cast() {
            double x = 0, y = 0, k = 0, c = 0; for (int i = 0; i < n; i++) if (strong[i] < .075f && light[i] > .22f && light[i] < .95f) { double v = 1 - strong[i] / .075; x += a[i] * v; y += b[i] * v; c += strong[i] * v; k += v; }
            if (k < 1) return;
            castA = (float) (x / k); castB = (float) (y / k); double together = Math.hypot(x, y) / Math.max(1e-6, c); castSure = burnt > .12f ? 0 : (float) (Math.min(1, k / n / .16) * Math.max(0, Math.min(1, (together - .55) / .3)));
        }

        /** Haze is where even the darkest corner of everything is pale, more so further away, which is higher up. A sheet of paper is as pale but has no far away. */
        private void haze() {
            float[] v = new float[n]; int k = 0, ups = 0, lows = 0; float up = 0, low = 0;
            for (int i = 0; i < n; i++) if (light[i] < .9f) { float x = v[k++] = 1 - (maps.close[i * 4 + 2] * light[i] + maps.close[i * 4 + 3]); if (i / w < h * .45f) { up += x; ups++; } else if (i / w > h * .7f) { low += x; lows++; } }
            if (k == 0 || k < n / 4 || empty > .8f) return;
            v = Arrays.copyOf(v, k); Arrays.sort(v); haze = clamp((at(.012) - .2) / .14, 0, 1) * clamp((.06 - colour) / .03, 0, 1) * clamp((v[k / 2] - .1) / .14, 0, 1) * clamp((up / Math.max(1, ups) - low / Math.max(1, lows) - .06) / .1, 0, 1);
        }

        /** An evening sky: smooth up to the top edge, warm somewhere, and brighter than the ground under it. */
        private void glow() {
            float up = 0, low = 0, open = 0, still = 0; int k = 0, o = 0, rows = Math.max(1, h / 8);
            for (int i = 0; i < n; i++) {
                boolean calm = Math.abs(light[i] - maps.close[i * 4] * light[i] - maps.close[i * 4 + 1]) < .014f; if (calm) still++; if (i / w < rows && calm && light[i] > .16f) open++;
                if (i / w > h * .72f) { low += light[i]; o++; }
                else if (calm && (hue[i] < 95 || hue[i] > 325) && strong[i] > .04f && light[i] > .28f) { glow++; up += light[i]; k++; }
            }
            empty = still / n; sky = open / (rows * w); fall = up / Math.max(1, k) / Math.max(.03f, low / Math.max(1, o)); glow = k == 0 || glow < .5f * n && up / k < low / Math.max(1, o) * 1.3f ? 0 : glow / n;
        }

        private void subject(List<Thing> things) {
            double best = 0; for (Thing t : things) { double v = t.sure * Math.sqrt(t.box.w() * t.box.h()) * (ALIVE.contains(t.name) ? 2.2 : .8) * (1 - .6 * Math.hypot(t.box.cx() - .5, t.box.cy() - .5)); if (t.sure > .4 && t.box.w() * t.box.h() > .012 && v > best) { best = v; name = t.name; box = t.box; sure = t.sure; } }
            if (name == null) return;
            int same = 0; for (Thing t : things) if (t.name.equals(name) && t.sure > .4) same++; many = same > 1; double in = 0, k = 0, out = 0, o = 0;
            for (int i = 0; i < n; i++) {
                double x = (i % w + .5) / w, y = (i / w + .5) / h, v = 0;
                for (Thing t : things) if (t.name.equals(name) && t.sure > .4) { Box q = t.box; double dx = (x - q.cx()) / q.w() * 2, dy = (y - q.cy()) / q.h() * 2; v = Math.max(v, 1 - (dx * dx + dy * dy) / .8); }
                if (v > 0) { in += light[i]; k++; } else { out += light[i]; o++; }
            }
            who = (float) (in / Math.max(1, k)); rest = (float) (out / Math.max(1, o)); whoShare = (float) (k / n);
        }

        boolean people() { return "person".equals(name); }
        boolean alive() { return name != null && ALIVE.contains(name); }
        /** Black almost everywhere, with a few lights in it. */
        boolean night() { return mean < .27f && at(.5) < .24f; }
        /** A warm sky over a dark ground. */
        boolean sunset() { return sky > .8f && whoShare < .3f && mean < .62f && (glow > .5f && colour > .07f || glow > .03f && fall > 1.95f); }
    }

    private static float clamp(double v, double lo, double hi) { return (float) Math.max(lo, Math.min(hi, v)); }
    private static double stops(double from, double to) { return 2.4 * Math.log(to / Math.max(.02, from)) / Math.log(2); }

    /** @param photo a small copy as it is cut now @param things what the finder saw in it, with places as shares of the photo */
    public static List<Finish> suggest(Rgb photo, List<Thing> things) {
        Rgb s = photo.fit(SIDE); Seen was = new Seen(s, things); String[] says = new String[2]; Edit best = correct(s, was, things, says);
        List<Finish> l = new ArrayList<>(); l.add(new Finish(says[0], says[1], round(best))); Finish parts = parts(was, best); if (parts != null) l.add(parts); moods(was, best, l); return l;
    }

    private static Edit round(Edit e) { for (int i = 0; i < e.dials.length; i++) e.dials[i] = Math.round(e.dials[i]); return e; }
    private static Seen after(Rgb s, Edit e, Seen was, List<Thing> things) { return new Seen(Develop.picture(s, new Plan(e, Looks.cube(e.look), was.maps.air, (double) s.w / s.h), was.maps, null), things); }

    /** The quiet correction. */
    private static Edit correct(Rgb s, Seen was, List<Thing> things, String[] says) {
        Edit e = new Edit(); boolean night = was.night(), glow = was.sunset(); double dark = 0, shade = 0, high = 0, tint = 0;

        // The colour of the light. Evening and night light belongs to the scene and stays.
        double off = Math.hypot(was.castA, was.castB);
        if (!night && !glow && was.castSure > .3 && off > .008) {
            double keep = was.castB > 0 ? .75 : was.mean > .72f ? .85 : .4, share = was.castSure * (1 - keep); float[] c = new float[3], o = new float[3]; double least = 9;
            Colour.fromLab(.7f, was.castA, was.castB, c); int bestW = 0, bestT = 0;
            for (int w = -40; w <= 40; w += 2) for (int t = -30; t <= 30; t += 2) {
                float[] m = Colour.whiteBalance(w / 100.0, t / 100.0); Colour.toLab(m[0] * c[0] + m[1] * c[1] + m[2] * c[2], m[3] * c[0] + m[4] * c[1] + m[5] * c[2], m[6] * c[0] + m[7] * c[1] + m[8] * c[2], o);
                double d = Math.hypot(o[1] - was.castA * (1 - share), o[2] - was.castB * (1 - share)) + 2e-5 * (Math.abs(w) + Math.abs(t)); if (d < least) { least = d; bestW = w; bestT = t; }
            }
            e.set(Dial.WARMTH, bestW).set(Dial.TINT, bestT); tint = off * share / .02;
        }
        if (was.haze > .15 && !night) e.set(Dial.HAZE, 8 + 34 * was.haze);

        Seen now = was;
        for (int pass = 0; pass < 4; pass++) {
            if (pass > 0 || !e.plain()) now = after(s, e, was, things);
            double lo = night ? .16 : glow ? .33 : was.spread < .11 || was.blue > .75 ? .34 : .43, hi = night ? .3 : .58;
            // Whole photo: brighter only as far as the lights allow, the rest comes from the shadows.
            if (now.mean < lo) {
                double want = stops(now.mean, lo) * (night ? .4 : .75), room = Math.max(0, stops(now.at(.97), .95)), ex = Math.min(want, room * .8), left = want - ex;
                e.set(Dial.EXPOSURE, Math.min(night ? 10 : 44, e.get(Dial.EXPOSURE) + ex / 2.5 * 100)); e.set(Dial.SHADOWS, Math.min(night || glow ? 22 : 58, e.get(Dial.SHADOWS) + left / 2.1 * 100)); if (pass == 0) dark = want;
            } else if (now.mean > hi && now.burnt + now.bright > .06 && was.at(.5) < .85) {          // a page or a white wall is meant to be bright
                double want = stops(now.mean, hi) * .55; e.set(Dial.EXPOSURE, Math.max(-24, e.get(Dial.EXPOSURE) + want / 2.5 * 100)); }
            // Who the photo is about must not stand in the dark.
            if (now.alive() && now.whoShare > .015 && !night && !glow && now.who < .40 && now.who < now.rest + .03) { double want = stops(now.who, .42) * .6; if (pass == 0) shade = Math.min(want, stops(now.who, Math.max(now.who, now.rest))); e.set(Dial.SHADOWS, Math.min(66, e.get(Dial.SHADOWS) + want / 2.1 * 100)); }
            // Bright parts that still hold something.
            double full = now.bright - now.burnt * 1.3; if (full > .04 && pass < 3) { double want = clamp(8 + full * 100, 0, 34) * .5 * clamp((was.cloud - .006) / .012, 0, 1) * clamp((.91 - was.at(.5)) / .1, 0, 1); if (pass == 0) high = full + now.burnt; e.set(Dial.HIGHLIGHTS, Math.max(-46, e.get(Dial.HIGHLIGHTS) - want)); }
            // Black and white point. Mist and night keep some of their softness.
            double soft = was.haze > .3 ? .5 : 1, low = now.at(.012), top = now.at(.992);
            if (low > .135) e.set(Dial.BLACKS, Math.max(-40, e.get(Dial.BLACKS) - (low - .115) * 150 * soft)); else if (low < .04 && now.drowned > .06 && !night && !glow) e.set(Dial.BLACKS, Math.min(16, e.get(Dial.BLACKS) + 5));
            if (top < .93 && !night) e.set(Dial.WHITES, Math.min(46, e.get(Dial.WHITES) + (.95 - top) * 190 * soft));
            // Depth: how far dark and light lie apart.
            double wants = Math.min(was.spread * 1.45, night ? 0 : was.haze > .3 ? .175 : .205); if (now.spread < wants) e.set(Dial.CONTRAST, Math.min(20, e.get(Dial.CONTRAST) + (wants - now.spread) * 140));
            // Never more plain white or plain black than there was, but for a trace.
            if (now.burnt > was.burnt + .006) { e.set(Dial.WHITES, e.get(Dial.WHITES) - 12); if (e.get(Dial.EXPOSURE) > 0) e.set(Dial.EXPOSURE, e.get(Dial.EXPOSURE) * .85); }
            if (now.drowned > was.drowned + .03) e.set(Dial.BLACKS, e.get(Dial.BLACKS) + 10);
        }
        double flat = Math.max(0, .19 - was.spread) * 9 + Math.max(0, .85 - was.at(.992)) * 2;
        if (!night) e.set(Dial.CONTRAST, Math.min(24, e.get(Dial.CONTRAST) + (was.people() ? 4 : 7)));
        // Colour: quiet ones a little, strong ones not at all, faces least.
        double pale = 0; now = after(s, e, was, things);
        if (was.colour > .012) { double want = night ? .07 : was.haze > .3 ? .075 : .095; pale = Math.max(0, want - now.colour); e.set(Dial.VIBRANCE, clamp((was.people() ? 5 : 8) + pale * 380, 0, was.people() ? 20 : 32)); }
        if (was.green > .12) band(e, 3, 0, -clamp(4 + was.green * 14, 0, 12), 0);                              // leaves turn neon first
        if (e.get(Dial.VIBRANCE) > 9) band(e, 6, 0, -12, 0);                                                                     // and shadows purple
        if (was.people()) { band(e, 0, 0, -6, 0); band(e, 1, 0, -6, 0); }
        if (glow) { e.set(Dial.VIBRANCE, Math.max(18, e.get(Dial.VIBRANCE))); e.set(Dial.SATURATION, 5); }
        if (was.whoShare < .25 || !was.people()) e.set(Dial.CLARITY, was.people() ? 6 : 13);
        if (night) e.set(Dial.NOISE, 22).set(Dial.COLOUR_NOISE, 30).set(Dial.CONTRAST, 8);

        String who = was.name == null ? null : was.many ? was.name.equals("person") ? "people" : was.name.equals("sheep") ? "sheep" : was.name + "s" : was.name; String[] c = says;
        if (night) say(c, "Keep it dark", "The dark suits this one, so it stays. The lights keep their glow and the grain is smoothed.");
        else if (glow) say(c, "Let it glow", "The warm light is the best of this one, so it comes out a little stronger.");
        else if (shade > .35 && shade >= dark * .7) say(c, "Light on the " + who, was.rest > .5 ? "Everything around is bright, so the " + who + " came out dark." : "The " + who + " came out darker than the rest.");
        else if (was.haze > .35) say(c, "Clear the air", "There's haze in front of everything. This takes some of it away.");
        else if (dark > .3) say(c, "Let in some light", "The whole photo came out a little dark.");
        else if (tint > .55) say(c, "Truer colours", "The light gave everything a tint of " + tone(was.castA, was.castB) + ".");
        else if (flat > .3) say(c, "More depth", "Dark and light lie close together here. This moves them apart.");
        else if (high > .14 && e.get(Dial.HIGHLIGHTS) < -20) say(c, "Calm the bright parts", "The brightest parts are close to plain white. This brings them down.");
        else if (pale > .035) say(c, "Wake the colours", "The colours look a little pale.");
        else say(c, "A light touch", "This one is nearly there. It only gets a little more depth and colour.");
        return e;
    }

    private static void say(String[] o, String name, String why) { o[0] = name; o[1] = why; }
    private static String tone(float a, float b) { double h = (Math.toDegrees(Math.atan2(b, a)) + 360) % 360; return h < 20 || h >= 330 ? "pink" : h < 75 ? "orange" : h < 112 ? "yellow" : h < 185 ? "green" : h < 285 ? "blue" : "purple"; }

    // ---- each part by itself ----

    /** Where the light in the photo comes from: a lamp, the sun, a window, or the bright strip over the horizon. */
    static final class Source { float x, y, rx, ry; boolean horizon, lamp; }

    static Source source(Seen s) {
        int w = s.w, h = s.h; float[] soft = Maps.box(s.light, w, h, Math.max(2, Math.round(Math.max(w, h) * .03f))); Source o = new Source();
        // The horizon first: the row where a bright sky ends and darker land or water begins, from one side to the other.
        if (s.sky > .55f) {
            float[] row = new float[h]; for (int y = 0; y < h; y++) { double v = 0; for (int x = 0; x < w; x++) v += soft[y * w + x]; row[y] = (float) (v / w); }
            int d = Math.max(3, h / 12), at = -1; float most = .13f; for (int y = h / 4; y < h * 7 / 8 && y + d < h; y++) { float v = row[y - d] - row[y + d]; if (v <= most) continue; int all = 0; for (int x = 0; x < w; x++) if (soft[(y - d) * w + x] - soft[(y + d) * w + x] > .05f) all++; if (all > w * .8) { most = v; at = y; } }
            if (at > 0 && open(s, at, d)) {
                int up = Math.max(0, at - d), best = 0; double v = -1; for (int x = 0; x < w; x++) if (soft[up * w + x] > v) { v = soft[up * w + x]; best = x; }
                o.horizon = true; o.x = (best + .5f) / w * .6f + .2f; o.y = (up + .5f) / h; o.rx = .52f * w / Math.max(w, h); o.ry = .10f; return o;
            }
        }
        float top = 0; for (float v : soft) top = Math.max(top, v); if (top < .6f || top - s.at(.5) < .24f) return null;
        double x = 0, y = 0, xx = 0, yy = 0, k = 0, hot = 0; float cut = Math.max(top - .14f, s.at(.5) + .16f); for (int i = 0; i < s.n; i++) if (soft[i] > cut) { double a = i % w + .5, b = i / w + .5; x += a; y += b; xx += a * a; yy += b * b; k++; if (s.light[i] > .93f) hot++; }
        if (k < 4 || k / s.n > .2) return null;
        x /= k; y /= k; double sx = Math.sqrt(Math.max(0, xx / k - x * x)), sy = Math.sqrt(Math.max(0, yy / k - y * y)), side = Math.max(w, h); if (Math.max(sx, sy) > side * .19) return null;               // light from everywhere has no place of its own
        o.x = (float) (x / w); o.y = (float) (y / h); o.rx = (float) Math.min(.4, .10 + 2.6 * sx / side); o.ry = (float) Math.min(.4, .10 + 2.6 * sy / side); o.lamp = top > .78f && hot > k * .3 && k / s.n < .08 && s.at(.5) < .42f && top - s.at(.5) > .42f; return o.lamp ? o : null;                                // a white wall or a pale shirt is only bright, and lights nothing
    }

    /** Whether it is sky down to that row: nothing dark starts before it in most columns, and it looks like a sky and not like a wall. */
    private static boolean open(Seen s, int at, int d) {
        float[] l = Maps.box(s.light, s.w, s.h, 1); int free = 0, sky = 0, all = 0, who = 0;
        for (int x = 0; x < s.w; x++) { int y = 3; while (y < s.h - 1 && l[y * s.w + x] > l[(y - 3) * s.w + x] - .13f) y++; if (Math.abs(y - at) <= d * 1.5) free++; if (s.box != null && (x + .5) / s.w > s.box.x0 && (x + .5) / s.w < s.box.x1 && (at + .5) / s.h > s.box.y0 && (at + .5) / s.h < s.box.y1) who++; }
        for (int y = 0; y < at - d / 2; y++) for (int x = 0; x < s.w; x++) { int i = y * s.w + x; all++; if (s.hue[i] > 205 && s.hue[i] < 285 && s.strong[i] > .02f && s.light[i] > .3f || s.light[i] > .78f || s.glow > 0 && s.light[i] > .28f && s.strong[i] > .04f || s.strong[i] < .03f && s.light[i] > .5f) sky++; }
        return free > s.w * .55 && sky > all * .75 && who < s.w * .5;
    }

    /** Lights the photo the way a stage is lit: who it is about gets lighter, what is around it steps back, and the light in it glows. Null when there is nothing to light by itself. */
    private static Finish parts(Seen s, Edit best) {
        if (s.empty > .8f || s.bright > .45f || s.mean > .66f && s.colour < .03f || s.colour < .012f && s.bright > .2f) return null;           // a sheet of paper has no stage
        Source q = source(s); boolean who = s.box != null && s.whoShare > .012f && s.whoShare < .6f, night = s.night(), grey = s.colour < .012f; if (q != null && who && !q.horizon) { double u = (q.x - s.box.cx()) / s.box.w() * 2, v = (q.y - s.box.cy()) / s.box.h() * 2; if (u * u + v * v < 1) q = null; }          // a white shirt is no lamp
        if (!who && q == null) return null;
        Edit e = best.copy(); float up = 0, low = 0, paper = 0, blue = 0; int rows = Math.max(1, s.h / 4); for (int i = 0; i < rows * s.w; i++) { up += s.light[i]; low += s.light[s.n - 1 - i]; if (s.light[i] > .93f) paper++; if (s.hue[i] > 205 && s.hue[i] < 285 && s.strong[i] > .035f) blue++; } double want = 0; up /= rows * s.w; low /= rows * s.w; paper /= rows * s.w; blue /= rows * s.w; List<String> darker = new ArrayList<>();
        if (who) {
            Spot a = new Spot(); a.kind = Spot.Kind.SUBJECT; a.soft = .5f; a.box = new float[] {(float) s.box.x0, (float) s.box.y0, (float) s.box.x1, (float) s.box.y1}; a.x = (float) s.box.cx(); a.y = (float) s.box.cy(); boolean face = s.people();
            want = clamp(stops(Math.max(.1, s.who), Math.max(.46, s.rest * 1.2)) * .5, night ? .15 : .22, .8) * clamp((.74 - s.who) / .22, .1, 1);
            by(a, Spot.Does.LIGHT, want * 50, Spot.Does.CONTRAST, face ? 2 : 6, Spot.Does.CLARITY, face ? 0 : 8, Spot.Does.COLOUR, face ? 0 : 4, Spot.Does.WARMTH, grey || face ? 0 : 3); e.spots.add(a);
        }
        if (low > .16f) {
            Spot a = new Spot(); a.kind = Spot.Kind.LINE; a.x = a.x2 = .5f; a.y = 1; a.y2 = q != null && q.horizon ? Math.max(.55f, q.y + .04f) : .56f;
            by(a, Spot.Does.LIGHT, -clamp(7 + (low - .16) * 40, 7, 20) * (who && s.box.y1 > .93 ? .65 : 1), Spot.Does.COLOUR, -4); e.spots.add(a); darker.add("foreground");
        }
        if (up > .3f && paper < .1f && !night && (q == null || q.horizon || q.y > .3) && (up < .5f || blue > .3f || s.glow > 0 || s.cloud > .014f)) {
            Spot a = new Spot(); a.kind = Spot.Kind.LINE; a.x = a.x2 = .5f; a.y = 0; a.y2 = q != null ? (float) clamp(q.y - (q.horizon ? .02 : .1), .25, .5) : .45f;
            by(a, Spot.Does.LIGHT, -clamp(4 + (up - .3) * 26, 4, 13), Spot.Does.HIGHLIGHTS, -8, Spot.Does.COLOUR, 5); e.spots.add(a); darker.add(s.sky > .5f && s.blue > .06f ? "sky" : "top");
        }
        if (q != null) {
            Spot a = new Spot(); a.kind = Spot.Kind.ROUND; a.x = q.x; a.y = q.y; a.rx = q.rx; a.ry = q.ry; a.soft = 1; boolean sun = s.glow > 0 && !grey;
            by(a, Spot.Does.LIGHT, q.horizon ? sun ? 14 : 8 : 4, Spot.Does.WARMTH, grey ? 0 : q.lamp ? 5 : sun ? 12 : 2, Spot.Does.COLOUR, sun ? 8 : q.lamp ? 4 : 3, Spot.Does.GLOW, q.lamp ? 9 : 0); e.spots.add(a);
            if (!grey && q.lamp) e.set(Dial.GLOW_WARMTH, 15);
        }
        if (e.spots.size() < 2) return null;
        if (e.get(Dial.VIBRANCE) > 0) e.set(Dial.VIBRANCE, e.get(Dial.VIBRANCE) * .6f);                    // more light on a part makes its colours stronger already
        plus(e, Dial.TEXTURE, 5, Dial.CONTRAST, 2, Dial.VIGNETTE, -7, Dial.GLOW, q != null && q.lamp ? 5 : 0); if (!grey && !s.people()) grade(e, 235, 4, 0, 0, 0, 0, 78, 3, 0);
        String glows = q == null ? "" : q.horizon && (s.blue > .06f || s.glow > 0) ? "the horizon lights up" : q.lamp ? "the brightest part glows a little" : "the brightest part stands out", why = who ? "The " + (s.sure > (s.alive() ? .6 : .8) ? s.many && s.people() ? "person" : s.name.replace('_', ' ') : "main thing") + (want < .1 ? " stands out more" : " gets lighter") + (darker.isEmpty() ? "" : want < .1 ? " because the rest gets darker" : " and the rest darker") + (q == null ? "." : ", and " + glows + ".")
            : "The " + String.join(" and the ", darker) + (darker.size() > 1 ? " get" : " gets") + " darker, and " + glows + ".";
        return new Finish("Light on each part", why, round(e));
    }

    private static void by(Spot s, Object... kv) { for (int i = 0; i < kv.length; i += 2) s.by[((Spot.Does) kv[i]).ordinal()] = Math.round(((Number) kv[i + 1]).doubleValue()); }

    // ---- moods ----

    private interface Mood { void on(Edit e); }
    private static void plus(Edit e, Object... kv) { for (int i = 0; i < kv.length; i += 2) { Dial d = (Dial) kv[i]; e.set(d, e.get(d) + ((Number) kv[i + 1]).doubleValue()); } }
    private static void grade(Edit e, float... v) { for (int i = 0; i < 9; i++) e.grade[i / 3][i % 3] = v[i]; }
    private static void band(Edit e, int i, float hue, float strength, float bright) { e.bands[i][0] = hue; e.bands[i][1] = strength; e.bands[i][2] = bright; }

    /** Adds the three moods that suit this scene best, the most fitting one first. */
    private static void moods(Seen s, Edit best, List<Finish> l) {
        boolean night = s.night(), glow = s.sunset(), food = s.name != null && FOOD.contains(s.name); List<Object[]> all = new ArrayList<>();
        boolean cold = s.castB < -.004f || s.blue > .18f || s.colour < .03f, snow = s.bright > .3f && s.colour < .05f;
        all.add(new Object[] {.5 + (food ? .5 : 0) + (s.colour > .08 ? .25 : 0) + (glow ? .15 : 0) - (s.people() ? .2 : 0) - (s.colour < .03 ? .5 : 0) - s.haze * .4, "Full colour", food ? "Richer colours make food look fresh." : "The colours are what this one is about, so they get stronger.",
            (Mood) e -> { plus(e, Dial.VIBRANCE, 16, Dial.SATURATION, 4, Dial.CONTRAST, 5, Dial.HIGHLIGHTS, -5); }});
        all.add(new Object[] {.68 + (s.green > .2 ? .15 : 0) + (glow ? .25 : 0) + (s.people() ? .1 : 0) - (s.blue > .45 ? .2 : 0) - (food ? .2 : 0) - (night ? .4 : 0) - (snow ? .5 : 0), "Low sun", "Warmer light, as if the sun stood lower.",
            (Mood) e -> { plus(e, Dial.WARMTH, 13, Dial.BLACKS, 5, Dial.HIGHLIGHTS, -6); grade(e, 40, 6, 1, 60, 5, 0, 75, 9, 1); band(e, 3, -10, e.bands[3][1] - 6, 0); band(e, 5, -3, -8, 0); }});
        all.add(new Object[] {.5 + (s.people() ? .25 : 0) + (s.mean > .5 ? .2 : 0) + (s.spread < .17 ? .1 : 0) - (night ? .6 : 0) - (glow ? .3 : 0) - (s.mean < .36 ? .3 : 0) - (s.colour > .1 && !s.people() ? .2 : 0), "Soft and bright", s.people() ? "Gentle light that is kind to skin." : "Gentle light and pale shadows.",
            (Mood) e -> { plus(e, Dial.EXPOSURE, 8, Dial.CONTRAST, -20, Dial.BLACKS, 18, Dial.CLARITY, -14, Dial.SATURATION, -6, Dial.WARMTH, 3); grade(e, 260, 4, 3, 0, 0, 0, 70, 5, 0); }});
        all.add(new Object[] {.4 + (s.cloud > .014 ? .3 : 0) + (s.blue > .1 && s.blue < .7 ? .12 : 0) + (s.haze > .2 ? .1 : 0) + (glow ? .15 : 0) - (s.people() ? .25 : 0) - (food ? .4 : 0) - (night ? .2 : 0), "Strong shapes", "Deeper light and dark, so the shapes stand out.",
            (Mood) e -> { plus(e, Dial.HIGHLIGHTS, -20, Dial.CONTRAST, 8, Dial.CLARITY, 16, Dial.EXPOSURE, -3, Dial.SATURATION, -6, Dial.VIGNETTE, -14); band(e, 5, 0, -6, -14); }});
        all.add(new Object[] {.2 + (cold ? .3 : -.2) + (night ? .35 : 0) + s.blue * .3 + s.haze * .3 - (s.people() ? .2 : 0) - (food ? .5 : 0) - (glow ? .15 : 0), "Cool and quiet", "Bluer shadows and softer colours, for a calm scene.",
            (Mood) e -> { plus(e, Dial.WARMTH, -9, Dial.SATURATION, -10, Dial.CONTRAST, -3, Dial.BLACKS, 5); grade(e, 250, 14, 0, 240, 4, 0, 70, 6, 0); }});
        all.add(new Object[] {.12 + (s.spread > .23 ? .2 : 0) + (s.people() ? .15 : 0) + (s.colour < .045 ? .3 : 0) + (night ? .15 : 0) - (glow ? .4 : 0) - (food ? .5 : 0) - (s.colour > .08 ? .3 : 0) - (s.colour < .008 ? 1 : 0), "Black and white", s.people() ? "Without colour, the eye goes to the face." : "The light and the shapes are strong enough without colour.",
            (Mood) e -> { e.set(Dial.VIBRANCE, 0); plus(e, Dial.SATURATION, -100, Dial.CONTRAST, 16, Dial.WHITES, 6, Dial.CLARITY, 6); band(e, 5, 0, 0, -30); band(e, 4, 0, 0, -14); band(e, 1, 0, 0, 14); band(e, 0, 0, 0, 6); }});
        if (night && s.at(.97) < .72f) { double room = clamp(stops(s.at(.97), .8), .3, 1.6) * (s.people() ? .7 : .85), strong = s.people() ? .3 : 1; Source q = source(s); all.add(new Object[] {1.2, "Light up the night", "The lights and their colours come up, and the dark stays black.",
            (Mood) e -> { plus(e, Dial.EXPOSURE, room / 2.5 * 100 - e.get(Dial.EXPOSURE), Dial.HIGHLIGHTS, -12, Dial.SHADOWS, 10, Dial.CONTRAST, 10, Dial.BLACKS, -12 - e.get(Dial.BLACKS), Dial.VIBRANCE, 12 * strong, Dial.NOISE, 14, Dial.COLOUR_NOISE, 20, Dial.GLOW, q != null && q.lamp ? 6 : 0); if (s.colour > .012f) e.set(Dial.GLOW_WARMTH, 20); }}); }
        all.sort((x, y) -> Double.compare((Double) y[0], (Double) x[0]));
        for (int i = 0; i < 3; i++) { Edit e = best.copy(); ((Mood) all.get(i)[3]).on(e); l.add(new Finish((String) all.get(i)[1], (String) all.get(i)[2], round(e))); }
    }
}
