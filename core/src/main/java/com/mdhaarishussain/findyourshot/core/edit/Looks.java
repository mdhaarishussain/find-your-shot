package com.mdhaarishussain.findyourshot.core.edit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The looks that come with the app. Each is an ordinary edit, made for this app and baked into a table of colours, so it sits on top of the person's own changes. */
public final class Looks {
    public static final class Look {
        public final String id, name, about; final Edit edit;
        Look(String id, String name, String about, Edit edit) { this.id = id; this.name = name; this.about = about; this.edit = edit; }
    }

    public static final int SIDE = 33;
    public static final List<Look> ALL = new ArrayList<>();
    private static final Map<String, Cube> MADE = new HashMap<>();

    private Looks() {}

    static {
        add("clear", "Clear air", "Crisp and clean, blues a little deeper", dials(Dial.CONTRAST, 22, Dial.VIBRANCE, 22, Dial.WHITES, 10), e -> { band(e, 5, -4, 12, -14); band(e, 4, 6, 6, -6); band(e, 1, 0, 0, 5); });
        add("latesun", "Late sun", "Warm light, soft shadows", dials(Dial.WARMTH, 26, Dial.CONTRAST, 8, Dial.VIBRANCE, 14, Dial.BLACKS, 14), e -> { grade(e, 40, 14, 4, 60, 10, 0, 75, 26, 2); band(e, 3, -22, -18, 0); band(e, 5, -6, -14, -4); });
        add("morning", "Soft morning", "Pale and calm, like light through a curtain", dials(Dial.CONTRAST, -26, Dial.WHITES, -8, Dial.BLACKS, 26, Dial.SATURATION, -10, Dial.EXPOSURE, 8), e -> { grade(e, 255, 12, 4, 0, 0, 0, 70, 12, 0); band(e, 3, 10, -20, 8); });
        add("bluehour", "Blue hour", "Cool dusk with the lamps left warm", dials(Dial.WARMTH, -20, Dial.CONTRAST, 14, Dial.SATURATION, -6), e -> { grade(e, 262, 34, -4, 255, 12, 0, 68, 24, 0); band(e, 5, 4, 14, -8); band(e, 1, 4, 10, 4); });
        add("oldprint", "Old print", "Faded blacks and mild colours", dials(Dial.CONTRAST, 4, Dial.SATURATION, -20, Dial.WARMTH, 8), e -> { e.curves[0] = new Curve(0, .085f, .25f, .26f, .72f, .77f, 1, .955f); grade(e, 190, 14, 0, 0, 0, 0, 85, 20, 0); band(e, 0, 8, -6, 4); band(e, 3, 14, -26, 0); });
        add("forest", "Deep forest", "Dark greens, quiet everything else", dials(Dial.CONTRAST, 20, Dial.SATURATION, -14, Dial.EXPOSURE, -5), e -> { band(e, 2, 22, -22, -16); band(e, 3, 16, -8, -24); band(e, 5, -14, -26, -12); grade(e, 170, 14, -4, 0, 0, 0, 62, 14, 0); });
        add("market", "Market day", "Rich reds and yellows, for food and streets", dials(Dial.CONTRAST, 18, Dial.VIBRANCE, 30, Dial.WARMTH, 8), e -> { band(e, 0, 5, 12, 2); band(e, 1, -3, 14, 5); band(e, 2, -10, 14, 4); band(e, 5, 0, -10, -12); });
        add("neon", "Night neon", "Teal shadows, bright signs", dials(Dial.CONTRAST, 24, Dial.VIBRANCE, 26, Dial.BLACKS, -8), e -> { grade(e, 215, 36, -2, 285, 8, 0, 20, 14, 0); band(e, 7, 0, 18, 6); band(e, 6, 8, 18, 6); band(e, 2, -16, 0, 0); });
        add("dust", "Dusty road", "Dry, sunburnt and low in colour", dials(Dial.CONTRAST, 12, Dial.SATURATION, -32, Dial.WARMTH, 20), e -> { grade(e, 55, 16, 2, 70, 12, 0, 82, 16, 0); band(e, 5, -18, -30, -8); band(e, 3, -26, -30, -4); });
        add("silver", "Silver", "Black and white with gentle greys", dials(Dial.SATURATION, -100, Dial.CONTRAST, 10, Dial.BLACKS, 8), e -> { band(e, 0, 0, 0, 14); band(e, 1, 0, 0, 16); band(e, 5, 0, 0, -18); band(e, 3, 0, 0, 6); });
        add("ink", "Ink", "Black and white with deep blacks and dark skies", dials(Dial.SATURATION, -100, Dial.CONTRAST, 52, Dial.WHITES, 14, Dial.BLACKS, -14), e -> { band(e, 5, 0, 0, -48); band(e, 4, 0, 0, -30); band(e, 1, 0, 0, 24); band(e, 0, 0, 0, 10); });
        add("ember", "Ember and teal", "Glowing skin against blue-green shadows", dials(Dial.CONTRAST, 10, Dial.SATURATION, -8), e -> { e.curves[1] = new Curve(0, 0, .22f, .175f, .5f, .545f, .78f, .80f, 1, .985f); e.curves[2] = new Curve(0, .01f, .24f, .235f, .52f, .525f, .8f, .82f, 1, .99f); e.curves[3] = new Curve(0, .045f, .2f, .235f, .5f, .485f, .8f, .775f, 1, .95f); band(e, 0, 12, 10, 4); band(e, 1, -10, 10, 4); band(e, 2, -26, -8, 0); band(e, 3, 40, -30, -6); band(e, 5, -22, -12, -6); });
        add("lagoon", "Lagoon", "Turquoise sky, olive leaves, creamy white", dials(Dial.CONTRAST, 14, Dial.BLACKS, 8), e -> { e.curves[0] = new Curve(0, .02f, .3f, .29f, .75f, .77f, 1, .965f); band(e, 5, -34, 6, 2); band(e, 4, -12, 4, 0); band(e, 3, -38, -34, -8); band(e, 2, 8, -22, 0); band(e, 1, 0, -4, 6); grade(e, 205, 10, 0, 0, 0, 0, 82, 20, 0); });
        add("bleach", "Bleached film", "Hard light and little colour", dials(Dial.CONTRAST, 38, Dial.SATURATION, -46, Dial.WHITES, 10, Dial.BLACKS, -4), e -> { band(e, 1, 0, 10, 8); band(e, 5, -8, -10, -12); grade(e, 225, 8, 0, 0, 0, 0, 80, 8, 0); });
        add("pier", "Faded pier", "Cream light and sea-green shadows, a little washed out", dials(Dial.CONTRAST, -8, Dial.SATURATION, -10), e -> { e.curves[0] = new Curve(0, .05f, .28f, .28f, .74f, .77f, 1, .97f); e.curves[1] = new Curve(0, 0, .25f, .225f, .7f, .725f, 1, 1); e.curves[2] = new Curve(0, .045f, .3f, .305f, .7f, .70f, 1, .965f); e.curves[3] = new Curve(0, .075f, .3f, .32f, .62f, .60f, 1, .87f); band(e, 5, -20, -8, 4); band(e, 3, 10, -20, 0); });
        add("violet", "Violet hour", "The purple minutes after sunset", dials(Dial.CONTRAST, 14, Dial.TINT, 12, Dial.WARMTH, -8, Dial.VIBRANCE, 14), e -> { grade(e, 285, 30, -3, 300, 14, 0, 35, 22, 0); band(e, 5, 16, 6, -8); band(e, 4, 22, -10, -4); band(e, 3, 20, -42, -14); band(e, 1, -14, 8, 4); band(e, 2, -30, -10, 0); });
        add("tea", "Tea stain", "Brown and white, like an old portrait", dials(Dial.SATURATION, -100, Dial.CONTRAST, 8, Dial.BLACKS, 16), e -> { grade(e, 62, 40, 0, 68, 36, 0, 82, 30, 0); band(e, 1, 0, 0, 12); });
    }

    private interface Touch { void on(Edit e); }

    private static void add(String id, String name, String about, Edit e, Touch t) { t.on(e); ALL.add(new Look(id, name, about, e)); }
    private static Edit dials(Object... kv) { Edit e = new Edit(); for (int i = 0; i < kv.length; i += 2) e.set((Dial) kv[i], ((Number) kv[i + 1]).doubleValue()); return e; }
    private static void band(Edit e, int i, float hue, float strength, float bright) { e.bands[i][0] = hue; e.bands[i][1] = strength; e.bands[i][2] = bright; }
    private static void grade(Edit e, float... v) { for (int i = 0; i < 9; i++) e.grade[i / 3][i % 3] = v[i]; }

    public static Look find(String id) { for (Look l : ALL) if (l.id.equals(id)) return l; return null; }

    /** The table for one of our own looks, made when it is first asked for. Null for none and for loaded files. */
    public static synchronized Cube cube(String id) {
        Look l = id == null ? null : find(id);
        if (l == null) return null;
        Cube c = MADE.get(id); if (c == null) MADE.put(id, c = Cube.bake(l.edit, SIDE, l.name));
        return c;
    }
}
