package com.mdhaarishussain.findyourshot.core.edit;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.mdhaarishussain.findyourshot.core.Box;
import com.mdhaarishussain.findyourshot.core.Rgb;
import com.mdhaarishussain.findyourshot.core.Thing;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.Test;

/** The maths of the editor against numbers that are known from elsewhere, and the promises that the sliders make. */
public class EditTest {
    // ---- colour ----

    @Test public void lightAndFileNumbersFollowTheStandard() {
        assertEquals(.21404, Colour.toLinear(.5f), 1e-4); assertEquals(.0030353, Colour.toLinear(10 / 255f), 1e-5); assertEquals(1, Colour.toLinear(1), 1e-6);
        for (int i = 0; i < 256; i++) assertEquals(i, Colour.toFile(Colour.toLinear(i / 255f)) * 255, .01);
    }

    @Test public void oklabMatchesItsPublishedValues() {
        float[] o = new float[3]; double[][] known = {{1, 0, 0, .62796, .22486, .12585}, {0, 1, 0, .86644, -.23389, .17950}, {0, 0, 1, .45201, -.03246, -.31153}, {1, 1, 1, 1, 0, 0}};
        for (double[] k : known) { Colour.toLab((float) k[0], (float) k[1], (float) k[2], o); for (int i = 0; i < 3; i++) assertEquals(k[3 + i], o[i], 4e-4); }
        Random r = new Random(3); float[] c = new float[3];
        for (int i = 0; i < 200; i++) { float a = r.nextFloat(), b = r.nextFloat(), d = r.nextFloat(); Colour.toLab(a, b, d, o); Colour.fromLab(o[0], o[1], o[2], c); assertEquals(a, c[0], 2e-3); assertEquals(b, c[1], 2e-3); assertEquals(d, c[2], 2e-3); }
    }

    @Test public void whiteBalanceWarmsCoolsAndKeepsGreyAsBright() {
        float[] none = Colour.whiteBalance(0, 0); for (int i = 0; i < 9; i++) assertEquals(i % 4 == 0 ? 1 : 0, none[i], 1e-4);
        for (double[] s : new double[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {.4, -.3}}) {
            float[] m = Colour.whiteBalance(s[0], s[1]); float r = m[0] + m[1] + m[2], g = m[3] + m[4] + m[5], b = m[6] + m[7] + m[8]; assertEquals(1, Colour.luma(r, g, b), 1e-4);
            if (s[1] == 0) assertEquals(s[0] > 0, r > b);
            if (s[0] == 0) assertEquals(s[1] > 0, r + b > 2 * g);
        }
    }

    // ---- the sliders ----

    private static float[] grey(Edit e, float v) { float l = Colour.toLinear(v); float[] c = {l, l, l}; float n = Colour.light(l); new Develop(new Plan(e, Looks.cube(e.look), new float[] {.9f, .9f, .9f}, 1), null).pixel(c, .5, .5, .5, .5, n, n, n, null); return c; }
    private static float[] colour(Edit e, float r, float g, float b) { float[] c = {Colour.toLinear(r), Colour.toLinear(g), Colour.toLinear(b)}; float n = Colour.light(Colour.luma(c[0], c[1], c[2])); new Develop(new Plan(e, null, new float[] {.9f, .9f, .9f}, 1), null).pixel(c, .5, .5, .5, .5, n, n, n, null); return c; }
    private static float[] lab(float[] file) { float[] o = new float[3]; Colour.toLab(Colour.toLinear(file[0]), Colour.toLinear(file[1]), Colour.toLinear(file[2]), o); return o; }
    private static double strong(float[] file) { float[] o = lab(file); return Math.hypot(o[1], o[2]); }
    private static double hue(float[] file) { float[] o = lab(file); return Math.toDegrees(Math.atan2(o[2], o[1])); }

    @Test public void anUntouchedEditChangesNothing() {
        Random r = new Random(5); Edit e = new Edit(); assertTrue(e.untouched());
        for (int i = 0; i < 300; i++) { float a = r.nextInt(256) / 255f, b = r.nextInt(256) / 255f, c = r.nextInt(256) / 255f; assertArrayEquals(new float[] {a, b, c}, colour(e, a, b, c), 1.2e-3f); }
    }

    @Test public void oneStopDoublesTheLight() {
        Edit e = new Edit().set(Dial.EXPOSURE, 40); // 100 is two and a half stops
        for (float l : new float[] {.01f, .05f, .12f, .2f}) assertEquals(l * 2, Colour.toLinear(grey(e, Colour.toFile(l))[0]), l * .02);
    }

    @Test public void brighterStaysBrighterWhateverTheSlidersDo() {
        Dial[] d = {Dial.EXPOSURE, Dial.CONTRAST, Dial.HIGHLIGHTS, Dial.SHADOWS, Dial.WHITES, Dial.BLACKS}; Random r = new Random(9);
        for (int k = 0; k < 160; k++) {
            Edit e = new Edit(); if (k < 12) e.set(d[k / 2], k % 2 == 0 ? 100 : -100); else for (Dial q : d) e.set(q, r.nextInt(141) - 70);
            float last = -1; for (int i = 0; i < 256; i++) { float v = grey(e, i / 255f)[0]; assertTrue(e.write() + " at " + i + ": " + v + " after " + last, v >= last - 2.5e-3f); assertTrue(v >= 0 && v <= 1); last = v; }
        }
    }

    @Test public void greyStaysGreyUnderTheColourSliders() {
        Edit e = new Edit().set(Dial.VIBRANCE, 100).set(Dial.SATURATION, 80).set(Dial.CONTRAST, 60).set(Dial.EXPOSURE, 30); for (float[] b : e.bands) { b[0] = 100; b[1] = 100; b[2] = 60; }
        for (int i = 0; i < 256; i += 5) { float[] c = grey(e, i / 255f); assertEquals(c[0], c[1], 2e-3); assertEquals(c[1], c[2], 2e-3); }
    }

    @Test public void contrastAndLightKeepTheHue() {
        for (Dial d : new Dial[] {Dial.CONTRAST, Dial.SHADOWS, Dial.WHITES, Dial.BLACKS}) for (int v : new int[] {-60, 60}) { Edit e = new Edit().set(d, v); for (float[] c : new float[][] {{.6f, .35f, .3f}, {.3f, .45f, .6f}, {.35f, .5f, .25f}}) assertEquals(d + " " + v, hue(c), hue(colour(e, c[0], c[1], c[2])), 6); }
    }

    @Test public void quietColoursGrowMoreThanSkinOrStrongOnes() {
        Edit e = new Edit().set(Dial.VIBRANCE, 60); float[] sky = {.55f, .62f, .70f}, skin = {.78f, .60f, .50f}, red = {.85f, .10f, .10f};
        double a = strong(colour(e, sky[0], sky[1], sky[2])) / strong(sky), b = strong(colour(e, skin[0], skin[1], skin[2])) / strong(skin), c = strong(colour(e, red[0], red[1], red[2])) / strong(red);
        assertTrue(a + " " + b + " " + c, a > 1.2 && b < 1.18 && c < 1.05 && b >= .999 && c >= .97);
    }

    @Test public void allColoursAtNothingIsBlackAndWhite() { Edit e = new Edit().set(Dial.SATURATION, -100); float[] c = colour(e, .8f, .3f, .2f); assertEquals(c[0], c[1], 3e-3); assertEquals(c[1], c[2], 3e-3); }

    @Test public void oneColourCanChangeWithoutTheOthers() {
        Edit e = new Edit(); e.bands[5][1] = -100; float[] blue = {.25f, .45f, .80f}, red = {.80f, .25f, .22f};
        assertTrue(strong(colour(e, blue[0], blue[1], blue[2])) < strong(blue) * .35); assertArrayEquals(red, colour(e, red[0], red[1], red[2]), 4e-3f);
    }

    @Test public void theShoulderIsSmoothAndEndsAtWhite() {
        for (float peak : new float[] {1.2f, 2, 5}) { float last = 0; for (int i = 0; i <= 500; i++) { float v = Develop.shoulder(peak * i / 500, peak); assertTrue(v >= last && v <= 1.0001f); last = v; } assertEquals(1, Develop.shoulder(peak, peak), 1e-4); }
    }

    @Test public void brightLightCanBeLiftedToo() { float last = -1; for (int i = 0; i <= 100; i++) { float v = grey(new Edit().set(Dial.HIGHLIGHTS, 100), i / 100f)[0]; assertTrue(v >= last - 1e-4); last = v; } assertTrue(grey(new Edit().set(Dial.HIGHLIGHTS, 100), .85f)[0] > .87f); }

    @Test public void smoothingNeverTurnsADarkSpeckIntoALightOne() {
        int w = 96, h = 96; byte[] p = new byte[w * h * 3]; java.util.Arrays.fill(p, (byte) 150); for (int k = 0; k < 3; k++) { p[(48 * w + 30) * 3 + k] = 20; p[(48 * w + 66) * 3 + k] = (byte) 250; }
        Rgb s = new Rgb(w, h, p); Maps m = new Maps(s); Rgb o = Develop.picture(s, new Plan(new Edit().set(Dial.TEXTURE, -100).set(Dial.CLARITY, -100), null, m.air, 1), m, null); int calm = o.px[(48 * w + 48) * 3] & 255;
        assertTrue((o.px[(48 * w + 30) * 3] & 255) <= calm + 1); assertTrue((o.px[(48 * w + 66) * 3] & 255) >= calm - 1);
    }

    @Test public void aBlownSkyDoesNotTurnGrey() { assertTrue(grey(new Edit().set(Dial.HIGHLIGHTS, -100), 1)[0] > .86f); assertTrue(grey(new Edit().set(Dial.HIGHLIGHTS, -100), .82f)[0] < .74f); }

    // ---- the curve ----

    @Test public void aCurveMeetsItsPointsAndNeverSwingsPastThem() {
        Curve c = new Curve(0, 0, .25f, .10f, .30f, .60f, .75f, .62f, 1, 1); for (float[] p : c.points) assertEquals(p[1], c.at(p[0]), 1e-5);
        float last = 0; for (int i = 0; i <= 400; i++) { float v = c.at(i / 400f); assertTrue(v >= last - 1e-6); last = v; }
        assertTrue(new Curve().flat()); assertFalse(c.flat());
    }

    @Test public void aCurveThatOnlyMovesItsEndsIsNotFlat() { assertTrue(new Curve().flat()); assertTrue(new Curve(0, 0, .4f, .4f, 1, 1).flat()); assertFalse(new Curve(.25f, .25f, 1, 1).flat()); assertFalse(new Curve(0, 0, .8f, .8f).flat()); }

    @Test public void pointsOfACurveDontPassEachOther() {
        Curve c = new Curve(); int i = c.grab(.5f, .5f, .05f); assertEquals(1, i); c.move(1, 3, 2); assertTrue(c.points.get(1)[0] < 1 && c.points.get(1)[1] <= 1); c.move(1, -3, -2); assertTrue(c.points.get(1)[0] > 0 && c.points.get(1)[1] >= 0);
        for (int k = 0; k < 20; k++) c.grab((k + .5f) / 20, .5f, .01f); assertTrue(c.points.size() <= 9);
    }

    // ---- the cut ----

    @Test public void everyPlaceGoesThereAndBack() {
        Random r = new Random(4);
        for (int k = 0; k < 60; k++) {
            Shape s = new Shape(); s.quarter = k % 4; s.flip = k % 3 == 0; s.tilt = r.nextInt(60) - 30; s.rise = r.nextInt(120) - 60; s.swing = r.nextInt(120) - 60; s.crop = Warp.fit(s, new Box(.1, .05, .9, .8), 4000, 3000); Warp w = new Warp(s, 4000, 3000);
            for (int i = 0; i < 20; i++) { double x = r.nextDouble(), y = r.nextDouble(); double[] q = w.source(x, y), p = w.output(q[0], q[1]); assertEquals(x, p[0], 1e-7); assertEquals(y, p[1], 1e-7); assertTrue(q[0] > -1e-3 && q[0] < 1.001 && q[1] > -1e-3 && q[1] < 1.001); }
        }
    }

    @Test public void aQuarterTurnPutsTheTopOnTheRight() {
        Shape s = new Shape(); s.quarter = 1; Warp w = new Warp(s, 4000, 3000); assertEquals(3000, w.outW()); assertEquals(4000, w.outH());
        double[] q = w.output(0, 0); assertEquals(1, q[0], 1e-9); assertEquals(0, q[1], 1e-9); // the old top left corner is now the top right one
    }

    @Test public void theCutOfTheCameraLandsOnTheSamePlace() {
        Box part = new Box(.2, .1, .6, .5);
        for (int k = 0; k < 4; k++) { Warp w = new Warp(Shape.of(part, k), 4000, 3000); Box n = w.needs(0, 0, 1, 1); assertEquals(part.x0, n.x0, 1e-9); assertEquals(part.y0, n.y0, 1e-9); assertEquals(part.x1, n.x1, 1e-9); assertEquals(part.y1, n.y1, 1e-9); }
    }

    @Test public void aVeryLongPhotoCanBeTiltedToo() { Shape s = new Shape(); s.tilt = 45; Box b = Warp.fit(s, s.crop, 10000, 100); assertTrue(b.w() > 0 && Warp.fits(s, b, 10000, 100)); }

    @Test public void aStraightenedPhotoHasNoEmptyCorners() {
        for (int t = -45; t <= 45; t += 5) for (int v = -100; v <= 100; v += 50) { Shape s = new Shape(); s.tilt = t; s.rise = v; s.swing = -v / 2f; Box b = Warp.fit(s, new Box(0, 0, 1, 1), 4000, 3000); assertTrue(t + " " + v, Warp.fits(s, b, 4000, 3000)); assertTrue(b.w() > .15); }
    }

    // ---- keeping and copying ----

    private static Edit busy() {
        Edit e = new Edit().set(Dial.EXPOSURE, 12).set(Dial.GRAIN, 40); e.shape.quarter = 1; e.shape.tilt = -3.5f; e.shape.crop = new Box(.1, .2, .8, .9); e.curves[2] = new Curve(0, .1f, .5f, .6f, 1, .9f); e.bands[4][2] = -30; e.grade[1][0] = 220; e.grade[1][1] = 33; e.gradeBalance = -20; e.look = "latesun"; e.lookStrength = 60;
        Spot s = new Spot(); s.kind = Spot.Kind.BRUSH; s.by[2] = -44; s.outside = true; Spot.Stroke k = new Spot.Stroke(); k.r = .03f; k.erase = true; Collections.addAll(k.path, .1f, .2f, .3f, .4f); s.strokes.add(k); e.spots.add(s); e.repairs.add(new Repair(.5f, .4f, .01f, .55f, .4f)); return e;
    }

    @Test public void anEditComesBackFromItsText() { Edit e = busy(), b = Edit.read(e.write()); assertEquals(e, b); assertEquals(e.write(), b.write()); assertNotEquals(e, new Edit()); }

    @Test public void aDamagedOrNewerTextStillOpens() {
        assertTrue(Edit.read("{}").untouched()); Edit e = Edit.read("{\"version\":9,\"dials\":{\"EXPOSURE\":900,\"UNKNOWN\":3,\"CONTRAST\":\"x\"},\"curves\":[[1,2],[0.5,1,0.2,0]],\"spots\":[{\"kind\":\"STAR\"},{}],\"shape\":{\"quarter\":-1,\"crop\":[0.9,0.9,0.1,0.1]}}");
        assertEquals(100, e.get(Dial.EXPOSURE), 0); assertEquals(0, e.get(Dial.CONTRAST), 0); assertEquals(3, e.shape.quarter); assertTrue(e.shape.whole()); assertTrue(e.spots.isEmpty()); assertTrue(e.curves[1].flat());
    }

    @Test public void copyingAFinishLeavesTheCutAndTheSpots() { Edit to = new Edit(); to.shape.tilt = 2; to.takeFinish(busy(), 1); assertEquals(2, to.shape.tilt, 0); assertTrue(to.spots.isEmpty() && to.repairs.isEmpty()); assertEquals(12, to.get(Dial.EXPOSURE), 0); assertEquals("latesun", to.look); to.takeFinish(busy(), .5f); assertEquals(6, to.get(Dial.EXPOSURE), 0); }

    @Test public void turningTurnsWhatIsSeenAlsoInAMirror() {
        for (boolean flip : new boolean[] {false, true}) {
            Shape s = new Shape(); s.quarter = 1; if (flip) s.mirror(); s.crop = new Box(.1, .2, .5, .9); double[] was = new Warp(s, 4000, 3000).output(.37, .44); Shape t = s.copy();
            for (int k = 0; k < 4; k++) { t.turn(); double[] q = new Warp(t, 4000, 3000).output(.37, .44); assertEquals(1 - was[1], q[0], 1e-6); assertEquals(was[0], q[1], 1e-6); was = q; }
            assertEquals(s.crop.x0, t.crop.x0, 1e-9); t.crop = s.crop; assertEquals(s, t); t.mirror(); double[] q = new Warp(t, 4000, 3000).output(.37, .44); assertEquals(1 - was[0], q[0], 1e-6); assertEquals(was[1], q[1], 1e-6); t.mirror(); t.crop = s.crop; assertEquals(s, t);
        }
    }

    @Test public void uprightWallsStayUprightWhenThePhotoIsTurned() {
        Shape s = new Shape(); s.rise = 30; s.swing = -12; s.tilt = 3; Warp a = new Warp(s, 4000, 3000); s.turn(); Warp b = new Warp(s, 4000, 3000);
        for (double x : new double[] {.3, .5, .7}) for (double y : new double[] {.35, .6}) { double[] p = a.output(x, y), q = b.output(x, y); assertEquals(1 - p[1], q[0], 2e-3); assertEquals(p[0], q[1], 2e-3); }
    }

    // ---- looks ----

    private static String cube(int n, String head) { StringBuilder b = new StringBuilder(head + "LUT_3D_SIZE " + n + "\n"); for (int z = 0; z < n; z++) for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) b.append(x / (n - 1f)).append(' ').append(y / (n - 1f)).append(' ').append(z / (n - 1f)).append('\n'); return b.toString(); }

    @Test public void aCubeFileIsReadAndAPlainOneChangesNothing() {
        Cube c = Cube.read(cube(5, "# made for a test\nTITLE \"Nothing\"\r\nDOMAIN_MIN 0 0 0\nDOMAIN_MAX 1 1 1\n")); assertEquals("Nothing", c.title); float[] o = new float[3]; c.at(.13f, .57f, .92f, o); assertArrayEquals(new float[] {.13f, .57f, .92f}, o, 1e-5f);
        Cube one = Cube.read("LUT_1D_SIZE 3\n0 0 0\n0.25 0.5 0.75\n1 1 1\n"); one.at(.5f, .5f, .5f, o); assertArrayEquals(new float[] {.25f, .5f, .75f}, o, 1e-4f);
    }

    @Test public void aCubeFileCanHoldASmallTableInFrontOfTheBigOne() {
        String big = cube(5, ""); StringBuilder b = new StringBuilder("\uFEFFLUT_1D_SIZE 3\nLUT_1D_INPUT_RANGE 0 1\nLUT_3D_SIZE 5\n0 0 0\n0.25 0.5 0.75\n1 1 1\n"); b.append(big, big.indexOf('\n') + 1, big.length());
        float[] o = new float[3]; Cube.read(b.toString()).at(.5f, .5f, .5f, o); assertArrayEquals(new float[] {.25f, .5f, .75f}, o, 1e-4f);
    }

    @Test public void aBrokenCubeFileSaysWhy() {
        for (String s : new String[] {"", "hello there", "LUT_3D_SIZE 3\n0 0 0\n", "LUT_3D_SIZE 900\n", "LUT_3D_SIZE 2\n0 0 x\n", "LUT_1D_SIZE 1\n0 0 0\n", "LUT_3D_SIZE -2\n", "LUT_1D_SIZE -9\n", "LUT_1D_SIZE 2\nLUT_1D_INPUT_RANGE -1e39 1e39\n0 0 0\n1 1 1\n"}) try { Cube.read(s); fail(s); } catch (IllegalArgumentException e) { assertTrue(e.getMessage().length() > 10); }
    }

    @Test public void everyLookIsItsOwnAndKeepsGreysInOrder() {
        HashSet<String> seen = new HashSet<>(); float[] o = new float[3];
        for (Looks.Look l : Looks.ALL) { assertTrue(seen.add(l.id) && seen.add(l.name)); Cube c = Looks.cube(l.id); float last = -1; for (int i = 0; i <= 64; i++) { c.at(i / 64f, i / 64f, i / 64f, o); float y = Colour.luma(o[0], o[1], o[2]); assertTrue(l.id + " " + i, y >= last - 2e-3); last = y; } }
        assertNull(Looks.cube(null)); assertNull(Looks.cube("no such look"));
    }

    // ---- masks, guides, grain ----

    @Test public void aBrushCoversItsPathAndCanBeTakenBack() {
        Spot.Stroke a = new Spot.Stroke(); a.r = .1f; Collections.addAll(a.path, .2f, .5f, .8f, .5f); int[] s = Masks.size(4000, 2000); assertArrayEquals(new int[] {768, 384}, s); byte[] m = Masks.strokes(List.of(a), s[0], s[1], .4f, null);
        assertEquals(255, m[192 * 768 + 384] & 255); assertEquals(0, m[20 * 768 + 384] & 255); Spot.Stroke b = a.copy(); b.erase = true; assertEquals(0, Masks.strokes(List.of(a, b), s[0], s[1], .4f, null)[192 * 768 + 384] & 255);
    }

    @Test public void oneMoreStrokeIsTheSameAsAllOfThemAgain() {
        List<Spot.Stroke> all = new ArrayList<>(); Random r = new Random(5); byte[] m = new byte[384 * 768];
        for (int k = 0; k < 9; k++) { Spot.Stroke a = new Spot.Stroke(); a.r = .02f + .2f * r.nextFloat(); a.erase = k % 4 == 3; float x = r.nextFloat(), y = r.nextFloat(); for (int i = 0; i < 1 + k * 3; i++) { a.path.add(x += .1f * (r.nextFloat() - .5f)); a.path.add(y += .1f * (r.nextFloat() - .5f)); } all.add(a); Masks.stroke(a, 384, 768, .6f, m); }
        assertArrayEquals(Masks.strokes(all, 384, 768, .6f, null), m);
        // Against the plain way of doing it, place by place.
        for (int q = 0; q < 4000; q++) {
            int x = r.nextInt(384), y = r.nextInt(768); double v = 0;
            for (Spot.Stroke a : all) { double near = 9, rad = a.r * 768; for (int i = 0; i < Math.max(1, a.path.size() / 2 - 1); i++) { double ax = a.path.get(i * 2) * 384, ay = a.path.get(i * 2 + 1) * 768, bx = i * 2 + 2 < a.path.size() ? a.path.get(i * 2 + 2) * 384 : ax, by = i * 2 + 2 < a.path.size() ? a.path.get(i * 2 + 3) * 768 : ay, d = (bx - ax) * (bx - ax) + (by - ay) * (by - ay), u = d == 0 ? 0 : Math.max(0, Math.min(1, ((x + .5 - ax) * (bx - ax) + (y + .5 - ay) * (by - ay)) / d)); near = Math.min(near, Math.hypot(x + .5 - ax - u * (bx - ax), y + .5 - ay - u * (by - ay)) / rad); } double c = 1 - Develop.smooth(1 - .95f * .6f, 1, (float) near); v = a.erase ? v * (1 - c) : v + (1 - v) * c; }
            assertEquals(v * 255, m[y * 384 + x] & 255, 3);
        }
    }

    @Test public void theGoldenLinesStandWhereTheyShould() {
        List<float[]> l = Guides.lines(Guides.Kind.GOLDEN, 0, 1.5); assertEquals(4, l.size()); assertEquals(.381966, l.get(0)[0], 1e-5); assertEquals(.618034, l.get(1)[0], 1e-5); assertTrue(Guides.lines(Guides.Kind.NONE, 0, 1).isEmpty());
        for (int t = 0; t < 4; t++) for (double w : new double[] {1.6, .7}) { float[] s = Guides.lines(Guides.Kind.SPIRAL, t, w).get(0), e = Guides.eye(t, w); assertEquals(e[0], s[s.length - 2], .02); assertEquals(e[1], s[s.length - 1], .02); for (float v : s) assertTrue(v > -1e-4 && v < 1.0001); }
    }

    @Test public void grainLeavesTheBrightnessAlone() { byte[] g = Grain.tile(); double s = 0; for (byte b : g) s += b & 255; assertEquals(128, s / g.length, 1.2); }

    // ---- parts and repairs ----

    @Test public void aThingIsCutOutOfItsBox() {
        int w = 320, h = 240; byte[] p = new byte[w * h * 3]; Random r = new Random(6); boolean[] in = new boolean[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int i = y * w + x; in[i] = Math.hypot((x - 170) / 48.0, (y - 130) / 80.0) < 1; double n = r.nextGaussian() * .05 + .06 * Math.sin(x * .3) * Math.cos(y * .4); p[i * 3] = u((in[i] ? .62 : .32) + n); p[i * 3 + 1] = u((in[i] ? .30 : .48) + n); p[i * 3 + 2] = u((in[i] ? .28 : .25) + n); }
        byte[] m = Cutout.mask(new Rgb(w, h, p), new Box(122 / 320.0, 50 / 240.0, 218 / 320.0, 210 / 240.0), w, h); int both = 0, any = 0; for (int i = 0; i < w * h; i++) { boolean k = (m[i] & 255) > 127; if (k && in[i]) both++; if (k || in[i]) any++; }
        assertTrue(both + " of " + any, both > any * .93);
        for (Box b : new Box[] {new Box(0, 0, 1, 1), new Box(.5, .5, .502, .502), new Box(.9, .9, 1, 1)}) assertEquals(64 * 48, Cutout.mask(new Rgb(64, 48, new byte[64 * 48 * 3]), b, 64, 48).length);
    }

    @Test public void pictureStripsOfOnePixelStopNothing() {
        Random r = new Random(4); for (int[] q : new int[][] {{1, 2}, {1, 300}, {400, 1}, {2, 2}, {1, 1}}) { byte[] p = new byte[q[0] * q[1] * 3]; r.nextBytes(p); if (q[1] == 2) java.util.Arrays.fill(p, 0, 3, (byte) 230); if (q[1] == 2) java.util.Arrays.fill(p, 3, 6, (byte) 255); Rgb s = new Rgb(q[0], q[1], p); assertEquals(4, Finishes.suggest(s, List.of(new Thing("person", .9, new Box(0, .2, 1, 1)))).size()); assertEquals(64 * 48, Cutout.mask(s, new Box(0, .2, 1, 1), 64, 48).length); }
    }

    @Test public void aBlemishDisappears() {
        int w = 400, h = 300; int[] clean = new int[w * h]; byte[] p = new byte[w * h * 3]; Random r = new Random(2);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { double v = .35 + .3 * x / w + .15 * y / h + r.nextGaussian() * .01; int i = y * w + x; clean[i] = (u(v) & 255) << 16 | (u(v * .9) & 255) << 8 | u(v * .7) & 255; boolean bad = Math.hypot(x - 200, y - 150) < 7; for (int k = 0; k < 3; k++) p[i * 3 + k] = bad ? 10 : (byte) (clean[i] >> 16 - 8 * k); }
        float rad = 10; float[] f = Heal.find(new Rgb(w, h, p), 200.5f / w, 150.5f / h, rad / w, List.of(), 0); assertTrue(Math.hypot(f[0] * w - 200, f[1] * h - 150) > 17); int side = 27, bad = 0; int[][] a = new int[2][side * side];
        for (int q = 0; q < 2; q++) for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) { int i = (((q == 0 ? 150 : (int) (f[1] * h)) + y - 13) * w + (q == 0 ? 200 : (int) (f[0] * w)) + x - 13) * 3; a[q][y * side + x] = (p[i] & 255) << 16 | (p[i + 1] & 255) << 8 | p[i + 2] & 255; }
        int[] o = Heal.patch(a[0], a[1], side, rad); assertEquals(0, o[0]);
        for (int y = 6; y < 21; y++) for (int x = 6; x < 21; x++) if (Math.hypot(x - 13, y - 13) < 7) { assertEquals(255, o[y * side + x] >>> 24); for (int k = 0; k < 3; k++) if (Math.abs((o[y * side + x] >> 16 - 8 * k & 255) - (clean[(150 + y - 13) * w + 200 + x - 13] >> 16 - 8 * k & 255)) > 14) bad++; }
        assertTrue("" + bad, bad < 12); float[] g = Heal.find(new Rgb(w, h, p), 200.5f / w, 150.5f / h, rad / w, List.of(new Repair(f[0], f[1], .03f, 0, 0)), 0); assertTrue(Math.hypot((f[0] - g[0]) * w, (f[1] - g[1]) * h) > 10); assertNull(Heal.find(new Rgb(20, 20, new byte[1200]), .5f, .5f, .4f, List.of(), 0));
    }

    // ---- the file ----

    private static byte[] exif(boolean place) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(200).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.put(new byte[] {'E', 'x', 'i', 'f', 0, 0, 'I', 'I', 42, 0}).putInt(8); b.putShort((short) 3);
        b.putShort((short) 0x0100).putShort((short) 4).putInt(1).putInt(4000); b.putShort((short) 0x0112).putShort((short) 3).putInt(1).putInt(6); b.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(60); b.putInt(150); while (b.position() < 66) b.put((byte) 0);
        b.putShort((short) 2); b.putShort((short) 1).putShort((short) 2).putInt(2).put(new byte[] {(byte) (place ? 'N' : 0), 0, 0, 0}); b.putShort((short) 2).putShort((short) 5).putInt(3).putInt(110); while (b.position() < 116) b.put((byte) 0);
        for (int i = 0; i < 6; i++) b.putInt(place ? i % 2 == 0 ? 22 : 1 : 0); return b.array();
    }

    @Test public void theFinishedFileOpensElsewhereWithItsStory() throws IOException {
        int w = 301, h = 203; byte[] p = new byte[w * h * 4]; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int i = (y * w + x) * 4; p[i] = (byte) (x * 255 / w); p[i + 1] = (byte) (y * 255 / h); p[i + 2] = (byte) (128 + 90 * Math.sin(x * .05) * Math.cos(y * .07)); }
        for (int threads : new int[] {1, 3}) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] e = Exif.finished(exif(true), w, h);
            try (JpegWriter j = new JpegWriter(o, w, h, 95, e, threads)) { for (int y = 0; y < h; y += 64) { int n = Math.min(64, h - y); j.strip(java.util.Arrays.copyOfRange(p, y * w * 4, (y + n) * w * 4), n); } j.finish(); }
            BufferedImage b = ImageIO.read(new ByteArrayInputStream(o.toByteArray())); assertEquals(w, b.getWidth()); assertEquals(h, b.getHeight()); double err = 0;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int i = (y * w + x) * 4, c = b.getRGB(x, y); for (int k = 0; k < 3; k++) { int d = (c >> 16 - 8 * k & 255) - (p[i + k] & 255); err += d * d; } }
            assertTrue("" + err, 10 * Math.log10(255 * 255 / (err / (w * h * 3))) > 42); byte[] back = Exif.from(new ByteArrayInputStream(o.toByteArray())); assertEquals(1, Exif.orientation(back)); assertTrue(Exif.hasPlace(back));
        }
    }

    @Test public void aBlankedPlaceIsLeftOut() { assertEquals(6, Exif.orientation(exif(false))); assertTrue(Exif.hasPlace(exif(true))); byte[] e = Exif.finished(exif(false), 10, 20); assertFalse(Exif.hasPlace(e)); assertEquals(2, e[14]); assertEquals(1, Exif.orientation(e)); assertNull(Exif.finished(null, 1, 1)); }

    @Test public void thePreviewFromBeforeTheCutIsWiped() {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(400).order(java.nio.ByteOrder.BIG_ENDIAN); b.put(new byte[] {'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42}).putInt(8); b.putShort((short) 2); b.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) 1).putShort((short) 0); b.putShort((short) 0x8769).putShort((short) 4).putInt(1).putInt(100); b.putInt(60);
        b.position(66); b.putShort((short) 2); b.putShort((short) 0x0201).putShort((short) 4).putInt(1).putInt(200); b.putShort((short) 0x0202).putShort((short) 4).putInt(1).putInt(150); b.putInt(0);
        b.position(106); b.putShort((short) 1); b.putShort((short) 0xa001).putShort((short) 3).putInt(1).putShort((short) 0xffff).putShort((short) 0); b.putInt(0); byte[] e = b.array(); java.util.Arrays.fill(e, 206, 356, (byte) 77); e[205] = e[356] = 5;
        byte[] f = Exif.finished(e, 30, 20); for (int i = 206; i < 356; i++) assertEquals(0, f[i]); assertEquals(5, f[205]); assertEquals(5, f[356]); assertEquals(1, f[117]); assertEquals(0, f[116]); assertEquals(77, e[210]);
    }

    @Test public void thePreviewIsWipedAlsoWhenABlankPlaceIsTakenOut() {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(java.util.Arrays.copyOf(exif(false), 400)).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.putInt(16 + 3 * 12, 194);
        b.position(200); b.putShort((short) 2); b.putShort((short) 0x0201).putShort((short) 4).putInt(1).putInt(250); b.putShort((short) 0x0202).putShort((short) 4).putInt(1).putInt(100); b.putInt(0); byte[] e = b.array(); java.util.Arrays.fill(e, 256, 356, (byte) 77);
        byte[] f = Exif.finished(e, 30, 20); assertEquals(2, f[14]); for (int i = 256; i < 356; i++) assertEquals(0, f[i]);
    }

    @Test public void aFileThatIsCutShortIsRefused() throws IOException { try (JpegWriter j = new JpegWriter(new ByteArrayOutputStream(), 16, 16, 90, null, 1)) { j.strip(new byte[16 * 8 * 4], 8); j.finish(); fail(); } catch (IOException e) { assertTrue(e.getMessage().contains("8 of 16")); } }

    // ---- the suggestions ----

    private static Rgb scene(double light, double colour) {
        int w = 160, h = 120; byte[] p = new byte[w * h * 3]; Random r = new Random(8);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { double v = (y < 45 ? .75 + .1 * Math.sin(x * .1) : .15 + .5 * Math.abs(Math.sin(x * .21) * Math.cos(y * .17))) * light + r.nextGaussian() * .008, b = y < 45 ? colour : -colour * .6; int i = (y * w + x) * 3; p[i] = u(v - b * .5); p[i + 1] = u(v + .02 * colour); p[i + 2] = u(v + b); }
        return new Rgb(w, h, p);
    }
    private static byte u(double v) { return (byte) Math.round(Math.max(0, Math.min(1, v)) * 255); }
    private static float mean(Rgb s, Edit e) { Maps m = new Maps(s); return new Finishes.Seen(Develop.picture(s, new Plan(e, Looks.cube(e.look), m.air, (double) s.w / s.h), m, null), List.of()).mean; }

    @Test public void aDarkPhotoGetsLighterAndANightStaysNight() {
        Rgb dark = scene(.55, .12); List<Finish> l = Finishes.suggest(dark, List.of()); assertTrue(mean(dark, l.get(0).edit) > mean(dark, new Edit()) + .03);
        int w = 160, h = 120; byte[] p = new byte[w * h * 3]; for (int i = 0; i < 60; i++) for (int k = 0; k < 3; k++) p[(40 * w + 50 + i % 10 + i / 10 * w) * 3 + k] = (byte) 240; Rgb night = new Rgb(w, h, p); assertTrue(mean(night, Finishes.suggest(night, List.of()).get(0).edit) < .1);
    }

    @Test public void everyPhotoGetsFourDifferentIdeasInPlainWords() {
        List<Rgb> all = new ArrayList<>(); for (double v : new double[] {.4, .8, 1, 1.25}) for (double c : new double[] {0, .1, .3}) all.add(scene(v, c)); byte[] white = new byte[3 * 64 * 48]; java.util.Arrays.fill(white, (byte) 255); all.add(new Rgb(64, 48, white)); all.add(new Rgb(64, 48, new byte[3 * 64 * 48])); all.add(new Rgb(9, 7, new byte[3 * 63]));
        for (Rgb s : all) for (List<Thing> t : List.of(List.<Thing>of(), List.of(new Thing("person", .9, new Box(.3, .3, .6, .95)), new Thing("dog", .8, new Box(.6, .6, .9, .95))))) {
            List<Finish> l = Finishes.suggest(s, t); assertEquals(4, l.size()); HashSet<String> names = new HashSet<>();
            for (Finish f : l) { assertTrue(names.add(f.name)); assertTrue(f.why, f.why.length() > 15 && f.why.length() < 105 && f.why.endsWith(".")); assertTrue(f.edit.shape.untouched() && f.edit.spots.isEmpty()); for (Dial d : Dial.values()) { assertEquals(f.edit.get(d), Math.round(f.edit.get(d)), 0); if (d != Dial.SATURATION) assertTrue(d + " " + f.edit.get(d), Math.abs(f.edit.get(d)) <= 80); } }
        }
    }

    @Test public void whitePaperStaysWhite() {
        int w = 160, h = 120; byte[] p = new byte[w * h * 3]; java.util.Arrays.fill(p, (byte) 246); for (int y = 20; y < 100; y += 8) for (int x = 20; x < 140; x++) if (x * 7 % 11 < 6) for (int k = 0; k < 3; k++) { p[(y * w + x) * 3 + k] = 40; p[((y + 1) * w + x) * 3 + k] = 60; }
        Rgb page = new Rgb(w, h, p); assertTrue(Finishes.suggest(page, List.of()).get(0).edit.write() + mean(page, Finishes.suggest(page, List.of()).get(0).edit) + " " + mean(page, new Edit()), mean(page, Finishes.suggest(page, List.of()).get(0).edit) > mean(page, new Edit()) - .012);
    }

    @Test public void theFirstIdeaDoesNotBurnOrDrownThePhoto() { for (double v : new double[] {.6, .9, 1.1}) { Rgb s = scene(v, .12); Maps m = new Maps(s); Edit e = Finishes.suggest(s, List.of()).get(0).edit; Finishes.Seen a = new Finishes.Seen(s, List.of()), b = new Finishes.Seen(Develop.picture(s, new Plan(e, null, m.air, 4 / 3.0), m, null), List.of()); assertTrue(b.burnt <= a.burnt + .02); assertTrue(b.drowned <= a.drowned + .06); } }
}
