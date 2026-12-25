package com.mdhaarishussain.findyourshot.core.edit;

import com.mdhaarishussain.findyourshot.core.Box;
import com.mdhaarishussain.findyourshot.core.Json;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Everything that was done to a photo, as numbers. The photo itself is never changed: a copy is made from it and this. */
public final class Edit {
    /** The eight colours that can be changed by themselves, and where they sit on Oklab's circle of hues, in degrees. */
    public static final String[] BANDS = {"Red", "Orange", "Yellow", "Green", "Aqua", "Blue", "Purple", "Pink"};
    public static final double[] BAND_AT = {25, 58, 103, 145, 195, 255, 300, 350};

    public final float[] dials = new float[Dial.values().length];
    public Shape shape = new Shape();
    /** For all colours together, then red, green and blue by themselves. */
    public final Curve[] curves = {new Curve(), new Curve(), new Curve(), new Curve()};
    /** For each colour: hue, strength and brightness, -100 to 100. */
    public final float[][] bands = new float[BANDS.length][3];
    /** Shadows, middle and highlights: hue in degrees, how much of it (0 to 100), brighter or darker (-100 to 100). */
    public final float[][] grade = new float[3][3];
    /** Where shadows end and highlights begin, -100 to 100. */
    public float gradeBalance;
    /** The name of a look, "file:" and a name for a loaded one, or null. */
    public String look;
    public float lookStrength = 100;
    public final List<Spot> spots = new ArrayList<>();
    public final List<Repair> repairs = new ArrayList<>();
    /** The paper around the photo and the date in its corner. */
    public Print print = new Print();

    public float get(Dial d) { return dials[d.ordinal()]; }
    public Edit set(Dial d, double v) { dials[d.ordinal()] = (float) Math.max(d.least, Math.min(d.most, v)); return this; }

    public Edit copy() { Edit e = new Edit(); e.takeFinish(this, 1); e.shape = shape.copy(); for (Spot s : spots) e.spots.add(s.copy()); e.repairs.addAll(repairs); e.print = print.copy(); return e; }

    /** Takes over the light, colour and detail of another edit, but not its cut, its spots or its repairs, which belong to one photo. */
    public void takeFinish(Edit o, float share) {
        for (Dial d : Dial.values()) dials[d.ordinal()] = o.get(d) * (d.kind ? 1 : share);
        for (int i = 0; i < 4; i++) curves[i] = share == 1 ? o.curves[i].copy() : blend(o.curves[i], share);
        for (int i = 0; i < bands.length; i++) for (int k = 0; k < 3; k++) bands[i][k] = o.bands[i][k] * share;
        for (int i = 0; i < 3; i++) { grade[i][0] = o.grade[i][0]; grade[i][1] = o.grade[i][1] * share; grade[i][2] = o.grade[i][2] * share; }
        gradeBalance = o.gradeBalance; look = o.look; lookStrength = o.lookStrength * share;
    }

    /** Takes over an idea: its finish, and its spots in place of those that an earlier idea brought. The person's own spots stay. */
    public void takeIdea(Edit idea, float share) {
        takeFinish(idea, share); spots.removeIf(s -> s.made);
        for (Spot s : idea.spots) if (spots.size() < Spot.MOST) { Spot c = s.copy(); c.made = true; for (int i = 0; i < c.by.length; i++) c.by[i] *= share; spots.add(c); }
    }
    /** The spots that an idea brought and nobody has touched. */
    public List<Spot> made() { List<Spot> l = new ArrayList<>(); for (Spot s : spots) if (s.made) l.add(s); return l; }

    /** Leaves only this one colour in the photo and takes the others out, or brings them back when they were out already. */
    public void only(int band) { boolean on = only() == band; for (int i = 0; i < bands.length; i++) if (i != band) bands[i][1] = on ? 0 : -100; if (!on && bands[band][1] < 0) bands[band][1] = 0; }
    /** The colour that was left alone by {@link #only(int)}, or -1. */
    public int only() { int k = -1; for (int i = 0; i < bands.length; i++) if (bands[i][1] > -100) { if (k >= 0) return -1; k = i; } return k; }

    private static Curve blend(Curve c, float share) { Curve o = new Curve(new float[0]); for (float[] p : c.points) o.points.add(new float[] {p[0], p[0] + (p[1] - p[0]) * share}); return o; }

    /** True when both have the same light, colour and detail, whatever their cuts, spots and repairs are. */
    public boolean sameFinish(Edit o) { Edit a = new Edit(), b = new Edit(); a.takeFinish(this, 1); b.takeFinish(o, 1); return a.equals(b); }

    /** True when light, colour and detail are as they were. */
    public boolean plain() {
        for (float d : dials) if (d != 0) return false;
        for (Curve c : curves) if (!c.flat()) return false;
        for (float[] b : bands) for (float v : b) if (v != 0) return false;
        for (float[] g : grade) if (g[1] != 0 || g[2] != 0) return false;
        return look == null || lookStrength == 0;
    }

    public boolean untouched() { return plain() && shape.untouched() && spots.isEmpty() && repairs.isEmpty() && print.untouched(); }

    @Override public boolean equals(Object x) {
        if (!(x instanceof Edit)) return false;
        Edit o = (Edit) x;
        return Arrays.equals(dials, o.dials) && shape.equals(o.shape) && Arrays.equals(curves, o.curves) && Arrays.deepEquals(bands, o.bands) && Arrays.deepEquals(grade, o.grade) && gradeBalance == o.gradeBalance
            && java.util.Objects.equals(look, o.look) && lookStrength == o.lookStrength && spots.equals(o.spots) && repairs.equals(o.repairs) && print.equals(o.print);
    }
    @Override public int hashCode() { return Arrays.hashCode(dials) * 31 + shape.hashCode(); }

    // ---- to text and back ----

    public String write() {
        Map<String, Object> m = Json.map("version", 1);
        Map<String, Object> d = Json.map(); for (Dial k : Dial.values()) if (get(k) != 0) d.put(k.name(), get(k));
        m.put("dials", d); m.put("shape", Json.map("quarter", shape.quarter, "flip", shape.flip, "tilt", shape.tilt, "rise", shape.rise, "swing", shape.swing, "crop", Arrays.<Object>asList(shape.crop.x0, shape.crop.y0, shape.crop.x1, shape.crop.y1)));
        List<Object> c = new ArrayList<>(); for (Curve k : curves) { List<Object> p = new ArrayList<>(); for (float[] q : k.points) { p.add(q[0]); p.add(q[1]); } c.add(p); }
        m.put("curves", c); m.put("bands", rows(bands)); m.put("grade", rows(grade)); m.put("gradeBalance", gradeBalance); m.put("look", look); m.put("lookStrength", lookStrength);
        List<Object> s = new ArrayList<>();
        for (Spot k : spots) {
            List<Object> t = new ArrayList<>(); for (Spot.Stroke q : k.strokes) t.add(Json.map("r", q.r, "erase", q.erase, "path", new ArrayList<Object>(q.path)));
            s.add(Json.map("kind", k.kind.name(), "at", row(k.x, k.y, k.rx, k.ry, k.turn, k.x2, k.y2, k.soft, k.reach), "colour", row(k.colour), "outside", k.outside, "made", k.made, "by", row(k.by), "strokes", t, "box", k.box == null ? null : row(k.box)));
        }
        m.put("spots", s); List<Object> r = new ArrayList<>(); for (Repair k : repairs) r.add(row(k.x, k.y, k.r, k.fromX, k.fromY)); m.put("repairs", r); if (!print.untouched()) m.put("print", Json.map("paper", print.paper.name(), "dark", print.dark, "date", print.date));
        return Json.write(m);
    }

    /** Reads what {@link #write} wrote. Anything missing or unknown is left as it is in an untouched photo, so an edit from a newer version still opens. */
    public static Edit read(String text) {
        Object m = Json.read(text); Edit e = new Edit();
        for (Dial k : Dial.values()) e.set(k, num(Json.get(m, "dials", k.name()), 0));
        Shape p = e.shape; p.quarter = Math.floorMod((int) num(Json.get(m, "shape", "quarter"), 0), 4); p.flip = Boolean.TRUE.equals(Json.get(m, "shape", "flip")); p.tilt = num(Json.get(m, "shape", "tilt"), 0); p.rise = num(Json.get(m, "shape", "rise"), 0); p.swing = num(Json.get(m, "shape", "swing"), 0);
        double[] b = new double[4]; for (int i = 0; i < 4; i++) b[i] = Json.get(m, "shape", "crop", i) instanceof Double ? Math.max(0, Math.min(1, (Double) Json.get(m, "shape", "crop", i))) : i / 2;
        if (b[2] > b[0] && b[3] > b[1]) p.crop = new Box(b[0], b[1], b[2], b[3]);
        for (int i = 0; i < 4; i++) if (Json.get(m, "curves", i) instanceof List) {
            float[] q = floats(Json.get(m, "curves", i)); boolean up = q.length >= 4; for (int k = 2; k + 1 < q.length; k += 2) up &= q[k] > q[k - 2];
            if (up) e.curves[i] = new Curve(q);
        }
        for (int i = 0; i < e.bands.length; i++) for (int k = 0; k < 3; k++) e.bands[i][k] = num(Json.get(m, "bands", i, k), 0);
        for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) e.grade[i][k] = num(Json.get(m, "grade", i, k), 0);
        e.gradeBalance = num(Json.get(m, "gradeBalance"), 0); e.look = Json.get(m, "look") instanceof String ? (String) Json.get(m, "look") : null; e.lookStrength = num(Json.get(m, "lookStrength"), 100);
        for (int i = 0; Json.get(m, "spots", i) != null && i < Spot.MOST; i++) {
            Object o = Json.get(m, "spots", i); Spot s = new Spot();
            try { s.kind = Spot.Kind.valueOf(String.valueOf(Json.get(o, "kind"))); } catch (IllegalArgumentException x) { continue; }
            float[] a = floats(Json.get(o, "at")); if (a.length < 9) continue;
            s.x = a[0]; s.y = a[1]; s.rx = a[2]; s.ry = a[3]; s.turn = a[4]; s.x2 = a[5]; s.y2 = a[6]; s.soft = a[7]; s.reach = a[8]; s.outside = Boolean.TRUE.equals(Json.get(o, "outside")); s.made = Boolean.TRUE.equals(Json.get(o, "made"));
            float[] c = floats(Json.get(o, "colour")), v = floats(Json.get(o, "by")), w = floats(Json.get(o, "box")); if (c.length == 3) s.colour = c; if (w.length == 4) s.box = w; System.arraycopy(v, 0, s.by, 0, Math.min(v.length, s.by.length));
            for (int k = 0; Json.get(o, "strokes", k) != null; k++) {
                Spot.Stroke t = new Spot.Stroke(); t.r = num(Json.get(o, "strokes", k, "r"), .05f); t.erase = Boolean.TRUE.equals(Json.get(o, "strokes", k, "erase"));
                for (float f : floats(Json.get(o, "strokes", k, "path"))) t.path.add(f);
                s.strokes.add(t);
            }
            e.spots.add(s);
        }
        for (int i = 0; Json.get(m, "repairs", i) != null; i++) { float[] r = floats(Json.get(m, "repairs", i)); if (r.length == 5) e.repairs.add(new Repair(r[0], r[1], r[2], r[3], r[4])); }
        for (Print.Paper k : Print.Paper.values()) if (k.name().equals(Json.get(m, "print", "paper"))) e.print.paper = k;
        e.print.dark = Boolean.TRUE.equals(Json.get(m, "print", "dark")); e.print.date = Boolean.TRUE.equals(Json.get(m, "print", "date")); return e;
    }

    private static float num(Object o, float other) { return o instanceof Double && !((Double) o).isNaN() ? ((Double) o).floatValue() : other; }
    private static List<Object> row(float... v) { List<Object> l = new ArrayList<>(); for (float f : v) l.add(f); return l; }
    private static List<Object> rows(float[][] v) { List<Object> l = new ArrayList<>(); for (float[] r : v) l.add(row(r)); return l; }
    private static float[] floats(Object o) { if (!(o instanceof List)) return new float[0]; List<?> l = (List<?>) o; float[] f = new float[l.size()]; for (int i = 0; i < f.length; i++) f[i] = num(l.get(i), 0); return f; }
}
