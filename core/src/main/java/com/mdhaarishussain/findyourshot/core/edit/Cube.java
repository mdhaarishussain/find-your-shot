package com.mdhaarishussain.findyourshot.core.edit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A table that turns every colour into another one: a film look, ours or one from a .cube file. */
public final class Cube {
    public final int side;
    /** Red runs fastest, then green, then blue. Three numbers each, as they stand in a file. */
    public final float[] v;
    public final String title;

    public Cube(int side, float[] v, String title) { if (v.length != side * side * side * 3) throw new IllegalArgumentException("size"); this.side = side; this.v = v; this.title = title; }

    /** How many layers of blue lie beside each other when the table is stored as a flat picture. */
    public int along() { return (int) Math.ceil(Math.sqrt(side)); }

    /** Reads the .cube format that video and photo programs share. Throws IllegalArgumentException with a plain reason when it can't. */
    public static Cube read(String text) {
        int three = 0, one = 0; if (text.startsWith("\uFEFF")) text = text.substring(1); String title = null; List<float[]> rows = new ArrayList<>(); float[] lo = {0, 0, 0}, hi = {1, 1, 1}, low = {0, 0, 0}, high = {1, 1, 1};
        for (String raw : text.split("\\r?\\n|\\r")) {
            String s = raw.trim(); if (s.isEmpty() || s.startsWith("#")) continue;
            String up = s.toUpperCase(Locale.ROOT); String[] f = s.split("\\s+");
            try {
                if (up.startsWith("TITLE")) title = s.substring(5).replace("\"", "").trim();
                else if (up.startsWith("LUT_3D_SIZE")) three = Integer.parseInt(f[1]);
                else if (up.startsWith("LUT_1D_SIZE")) one = Integer.parseInt(f[1]);
                else if (up.startsWith("DOMAIN_MIN")) lo = three(f, 1);
                else if (up.startsWith("DOMAIN_MAX")) hi = three(f, 1);
                else if (up.startsWith("LUT_3D_INPUT_RANGE")) { float a = Float.parseFloat(f[1]), b = Float.parseFloat(f[2]); lo = new float[] {a, a, a}; hi = new float[] {b, b, b}; }
                else if (up.startsWith("LUT_1D_INPUT_RANGE")) { float a = Float.parseFloat(f[1]), b = Float.parseFloat(f[2]); low = new float[] {a, a, a}; high = new float[] {b, b, b}; }
                else if (Character.isLetter(s.charAt(0))) continue;
                else rows.add(three(f, 0));
            } catch (RuntimeException e) { throw new IllegalArgumentException("This file has a line I can't read: " + (s.length() > 40 ? s.substring(0, 40) : s)); }
            if (rows.size() > 129 * 129 * 129) throw new IllegalArgumentException("This look is too big");
        }
        if (three == 0 && one == 0) throw new IllegalArgumentException("This isn't a .cube look");
        if (three != 0 && (three < 2 || three > 129)) throw new IllegalArgumentException("This look has a size I can't use");
        if (one != 0 && (one < 2 || one > 65536)) throw new IllegalArgumentException("This look has a size I can't use");
        if (rows.size() < three * three * three + one) throw new IllegalArgumentException("This look is cut short");
        if (three == 0 && !(low[0] == 0 && high[0] == 1)) { lo = low; hi = high; }
        if (three == 0) { low = lo; high = hi; }
        for (int k = 0; k < 3; k++) if (!(hi[k] - lo[k] > 0 && high[k] - low[k] > 0) || Float.isInfinite(hi[k] - lo[k]) || Float.isInfinite(high[k] - low[k])) throw new IllegalArgumentException("This look has a range I can't use");
        // Put on a grid from 0 to 1 that is no bigger than the graphics chip needs.
        final int n = three > 0 ? Math.min(three, 65) : 33; final float[][] t = rows.toArray(new float[0][]); final int from = three, first = one; float[] o = new float[n * n * n * 3], q = new float[4]; int i = 0;
        for (int b = 0; b < n; b++) for (int g = 0; g < n; g++) for (int r = 0; r < n; r++) {
            float[] c = {r / (n - 1f), g / (n - 1f), b / (n - 1f)};
            // Some programs put a table for each colour in front of the big one.
            if (first > 0) for (int k = 0; k < 3; k++) { float x = Math.max(0, Math.min(1, (c[k] - low[k]) / (high[k] - low[k]))) * (first - 1); int j = Math.min(first - 2, (int) x); c[k] = t[j][k] * (1 - (x - j)) + t[j + 1][k] * (x - j); }
            if (from > 0) { for (int k = 0; k < 3; k++) c[k] = Math.max(0, Math.min(1, (c[k] - lo[k]) / (hi[k] - lo[k]))); between(t, first, from, c[0], c[1], c[2], q); } else for (int k = 0; k < 3; k++) q[k] = c[k];
            for (int k = 0; k < 3; k++) o[i++] = Math.max(0, Math.min(1, q[k]));
        }
        return new Cube(n, o, title == null || title.isEmpty() ? null : title);
    }

    private static float[] three(String[] f, int at) { float[] v = new float[3]; for (int k = 0; k < 3; k++) { v[k] = Float.parseFloat(f[at + k]); if (Float.isNaN(v[k]) || Float.isInfinite(v[k])) throw new NumberFormatException(); } return v; }

    private static void between(float[][] t, int skip, int n, float r, float g, float b, float[] o) {
        float x = r * (n - 1), y = g * (n - 1), z = b * (n - 1); int i = Math.min(n - 2, (int) x), j = Math.min(n - 2, (int) y), l = Math.min(n - 2, (int) z); float fx = x - i, fy = y - j, fz = z - l;
        for (int k = 0; k < 3; k++) {
            float s = 0; for (int c = 0; c < 8; c++) s += ((c & 1) > 0 ? fx : 1 - fx) * ((c & 2) > 0 ? fy : 1 - fy) * ((c & 4) > 0 ? fz : 1 - fz) * t[skip + ((l + (c >> 2)) * n + j + (c >> 1 & 1)) * n + i + (c & 1)][k];
            o[k] = s;
        }
    }

    /** The colour that this one turns into, between the points of the table like the graphics chip does it. */
    public void at(float r, float g, float b, float[] o) {
        int n = side; float x = Math.max(0, Math.min(1, r)) * (n - 1), y = Math.max(0, Math.min(1, g)) * (n - 1), z = Math.max(0, Math.min(1, b)) * (n - 1); int i = Math.min(n - 2, (int) x), j = Math.min(n - 2, (int) y), l = Math.min(n - 2, (int) z); float fx = x - i, fy = y - j, fz = z - l;
        for (int k = 0; k < 3; k++) {
            float s = 0; for (int c = 0; c < 8; c++) s += ((c & 1) > 0 ? fx : 1 - fx) * ((c & 2) > 0 ? fy : 1 - fy) * ((c & 4) > 0 ? fz : 1 - fz) * v[(((l + (c >> 2)) * n + j + (c >> 1 & 1)) * n + i + (c & 1)) * 3 + k];
            o[k] = s;
        }
    }

    /** Turns an edit into a table. Only its light and colour count, since a table knows nothing about a pixel's place or neighbours. */
    public static Cube bake(Edit e, int side, String title) {
        Plan p = new Plan(e, null, new float[] {.9f, .9f, .9f}, 1); Develop d = new Develop(p, null); float[] o = new float[side * side * side * 3], c = new float[3]; int i = 0;
        for (int b = 0; b < side; b++) for (int g = 0; g < side; g++) for (int r = 0; r < side; r++) {
            c[0] = Colour.toLinear(r / (side - 1f)); c[1] = Colour.toLinear(g / (side - 1f)); c[2] = Colour.toLinear(b / (side - 1f)); float l = Colour.light(Colour.luma(c[0], c[1], c[2]));
            d.pixel(c, .5, .5, .5, .5, l, l, l, null); for (int k = 0; k < 3; k++) o[i++] = c[k];
        }
        return new Cube(side, o, title);
    }
}
