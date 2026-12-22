package com.mdhaarishussain.findyourshot.core;

import java.util.List;
import java.util.Locale;

/** Short words for an offline pick. They only say what was measured. */
final class Tips {
    private Tips() {}

    static String[] offline(Box f, Rules r, List<Thing> things, int w, int h, int compared) {
        boolean tight = f.area() < .35 * w * h, sideways = f.w() > f.h() * 1.1 && h > w, upright = f.h() > f.w() * 1.1 && w > h;
        String who = r.group != null && r.group.overlap(f) > .9 * r.group.area() ? "the " + name(r) : null, tip, why;
        if (who == null) {
            tip = tight ? "Zoom in on this part" : "Keep just this part";
            why = String.format(Locale.ROOT, "The strongest of %,d frames I compared.", compared);
        } else {
            tip = (tight ? "Zoom in on " : "Frame ") + who; double u = (r.group.cx() - f.x0) / f.w(); int out = 0;
            for (Thing t : things) if (t != r.subject && t.box.overlap(f) < .1 * t.box.area() && t.box.area() > .004 * w * h) out++;
            boolean many = r.inGroup > 1 || r.subject.name.equals("person");
            if (Math.abs(u - .5) < .09) why = out > 1 ? "Centred, with " + out + " other things left out." : many ? "They sit in the middle and fill the frame." : "It sits in the middle and fills the frame.";
            else why = (u < .5 ? "Left" : "Right") + " of centre, with open space beside " + (many ? "them." : "it.");
        }
        if (sideways) tip += ", phone sideways";
        else if (upright) tip += ", phone upright";
        return new String[] {tip, why};
    }

    private static String name(Rules r) {
        String n = r.subject.name.replace('_', ' ');
        if (n.equals("tv")) n = "TV";
        if (r.inGroup < 2) return n;
        switch (n) {
            case "person": return "people";
            case "sheep": return "sheep";
            case "bus": case "bench": case "couch": case "wine glass": case "sandwich": case "toothbrush": return n + "es";
            case "knife": return "knives";
            case "scissors": case "skis": return n;
            default: return n + "s";
        }
    }
}
