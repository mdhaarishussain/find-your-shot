package com.mdhaarishussain.findyourshot.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class CoreTest {
    // ---- picking ----

    private static float[] flat(int n) { float[] f = new float[n]; for (int i = 0; i < n; i++) f[i] = (float) Math.sin(i * .37) * .1f; return f; }

    private static Finder.Result pick(int w, int h, Thing... things) {
        Frames fr = new Frames(w, h); List<Thing> l = new ArrayList<>(); Collections.addAll(l, things); return Finder.rank(fr, flat(fr.boxes.size()), l, 5.2, w, h, 1, 1);
    }

    @Test public void everyFrameLiesInsideThePicture() {
        for (int[] s : new int[][] {{480, 640}, {640, 480}, {640, 640}, {360, 640}}) for (Box b : new Frames(s[0], s[1]).boxes) assertTrue(b + "", b.x0 >= -1e-6 && b.y0 >= -1e-6 && b.x1 <= s[0] + 1e-6 && b.y1 <= s[1] + 1e-6);
    }

    @Test public void aDogIsFramedWholeAndNotLost() {
        Box dog = new Box(300, 300, 400, 420); Finder.Result r = pick(480, 640, new Thing("dog", .9, dog)); Box f = r.ideas.get(0).frame;
        assertEquals(dog.area(), dog.overlap(f), 1e-6); assertTrue(f.area() < .6 * 480 * 640); assertTrue(r.ideas.get(0).tip, r.ideas.get(0).tip.contains("the dog"));
    }

    @Test public void peopleSideBySideStayTogether() {
        Thing a = new Thing("person", .9, new Box(150, 200, 210, 400)), b = new Thing("person", .85, new Box(225, 205, 285, 405)); Box f = pick(480, 640, a, b).ideas.get(0).frame;
        assertEquals(a.box.area(), a.box.overlap(f), 1e-6); assertEquals(b.box.area(), b.box.overlap(f), 1e-6);
    }

    @Test public void otherIdeasAreDifferentPictures() {
        List<Idea> l = pick(480, 640, new Thing("dog", .9, new Box(300, 300, 400, 420))).ideas; assertTrue(l.size() >= 3);
        for (int i = 0; i < l.size(); i++) for (int j = 0; j < i; j++) assertTrue(l.get(i).frame.iou(l.get(j).frame) <= .451);
    }

    @Test public void anEmptySceneStillGetsAnAnswer() { assertNotNull(pick(480, 640).ideas.get(0)); }

    @Test public void shrinkingKeepsTheAverageColour() {
        byte[] p = new byte[300 * 200 * 3]; for (int i = 0; i < p.length; i++) p[i] = (byte) (i % 3 == 0 ? 200 : 40);
        Rgb s = new Rgb(300, 200, p).fit(64); assertEquals(64, s.w); assertEquals(43, s.h); assertEquals(200, s.px[30] & 255); assertEquals(40, s.px[31] & 255);
    }

    @Test public void theChipsPictureIsTurnedUpright() {
        int w = 60, h = 80; byte[] up = new byte[w * h]; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) up[y * w + x] = (byte) (x * 3 + (y > 40 ? 60 : 0));
        for (int turn : new int[] {0, 90, 180, 270}) {
            boolean side = turn % 180 == 90; int cw = side ? h : w, ch = side ? w : h, rs = cw + 7; byte[] chip = new byte[(ch + 2) * rs];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {                                    // turning the chip's picture clockwise by `turn` gives `up`
                int sx = turn == 0 ? x : turn == 90 ? y : turn == 180 ? cw - 1 - x : cw - 1 - y, sy = turn == 0 ? y : turn == 90 ? ch - 1 - x : turn == 180 ? ch - 1 - y : x; chip[(sy + 2) * rs + sx + 3] = up[y * w + x];
            }
            byte[] s = Upright.small(chip, rs, 1, 3, 2, cw, ch, turn, w, h); assertEquals("turn " + turn, java.util.Arrays.toString(up), java.util.Arrays.toString(s));
            int[] r = Upright.onChip(new Box(10 / 60., 20 / 80., 30 / 60., 60 / 80.), turn, 3, 2, cw, ch); assertEquals(800, (r[2] - r[0]) * (r[3] - r[1]));
            int corner = chip[(turn == 0 || turn == 270 ? r[1] : r[3] - 1) * rs + (turn == 0 || turn == 90 ? r[0] : r[2] - 1)] & 255; assertEquals("turn " + turn, up[20 * w + 10] & 255, corner);
        }
    }

    // ---- keeping the frame pinned ----

    private static double[] mul(double[] a, double[] b) { double[] c = new double[9]; for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) c[i * 3 + j] += a[i * 3 + k] * b[k * 3 + j]; return c; }

    @Test public void theFrameIsFoundAgainByTurningAndZooming() {
        int w = 120, h = 160; double f = 80 / Math.tan(Math.toRadians(67) / 2); double[] eye = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        for (int s = 0; s < 3; s++) {
            World world = World.blobs(900, 1200, 80, s); Tracker t = new Tracker(world.shot(eye, f, w, h, 1, 0, 2, null), w, h, 67); Guide g = new Guide(new Box(62, 20, 104, 76), w, h);
            double yaw = 0, pitch = 0, zoom = 1; Guide.Look l = null; int fits = 0;
            for (int k = 0; k < 90; k++) {
                byte[] pic = world.shot(mul(Tracker.turn(pitch, 0, 0), Tracker.turn(0, -yaw, 0)), f * zoom, w, h, 1 + .1 * Math.sin(k * .1), 0, 4, null); assertTrue("lost at " + k, t.next(pic)); l = g.look(t, false);
                // a person who follows the arrows, and the app's own slow zoom
                double view = Math.atan(h / 2.0 / (f * zoom)); yaw += Math.max(-.02, Math.min(.02, l.right * view * .75 * .3)); pitch += Math.max(-.02, Math.min(.02, l.down * view * .3)); zoom *= Math.max(.97, Math.min(1.03, l.zoomBy)); zoom = Math.max(1, zoom);
                if (l.fits) fits++;
            }
            assertTrue("fits at the end " + l.say + " fill " + l.fill, l.fits); assertTrue(fits > 20); assertEquals(0, l.quarter); assertEquals(.9, l.fill, .08);
        }
    }

    @Test public void itSaysSoWhenTheSceneIsGone() {
        int w = 120, h = 160; double f = 80 / Math.tan(Math.toRadians(67) / 2); double[] eye = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        Tracker t = new Tracker(World.blobs(900, 1200, 80, 1).shot(eye, f, w, h, 1, 0, 2, null), w, h, 67); World other = World.blobs(900, 1200, 80, 99);
        for (int k = 0; k < 5; k++) assertFalse(t.next(other.shot(eye, f, w, h, 1, 0, 4, null)));
        assertEquals(5, t.misses());
    }

    @Test public void theArrowPointsAtTheFrame() {
        int w = 120, h = 160; double f = 80 / Math.tan(Math.toRadians(67) / 2); double[] eye = {1, 0, 0, 0, 1, 0, 0, 0, 1}; World world = World.blobs(900, 1200, 80, 2);
        Tracker t = new Tracker(world.shot(eye, f, w, h, 1, 0, 2, null), w, h, 67);
        Guide.Look l = new Guide(new Box(90, 60, 118, 98), w, h).look(t, false); assertEquals("Turn right", l.say); assertTrue(l.wayX > .9);
        l = new Guide(new Box(46, 2, 74, 30), w, h).look(t, false); assertEquals("Tilt up", l.say);
        l = new Guide(new Box(42, 60, 72, 100), w, h).look(t, false); assertEquals("A touch left", new Guide(new Box(38, 60, 68, 100), w, h).look(t, false).say); assertTrue(l.inView);
    }

    @Test public void wordsStillFitWhenThePhoneIsHeldSideways() {
        int w = 120, h = 160; double f = 80 / Math.tan(Math.toRadians(67) / 2); double[] eye = {1, 0, 0, 0, 1, 0, 0, 0, 1}; World world = World.blobs(900, 1200, 80, 2); Box right = new Box(76, 66, 108, 90), low = new Box(44, 112, 76, 136);
        for (int way : new int[] {1, -1}) {
            Tracker t = new Tracker(world.shot(eye, f, w, h, 1, 0, 2, null), w, h, 67);
            for (int k = 1; k <= 40; k++) assertTrue(t.next(world.shot(Tracker.turn(0, 0, way * Math.PI / 2 * k / 40), f, w, h, 1, 0, 3, null)));
            Guide.Look a = new Guide(right, w, h).look(t, false), b = new Guide(low, w, h).look(t, false); assertEquals(way == 1 ? 1 : 3, a.quarter); assertTrue(a.say, a.say.endsWith("right")); assertTrue(b.say, b.say.endsWith("down")); assertTrue(a.part.h() > 0 && a.part.w() * 120 < a.part.h() * 160);
        }
    }

    // ---- the online AI, against a pretend server ----

    private static final byte[] JPEG = {1, 2, 3};
    private interface Try { void run(String address, List<String> asked) throws Exception; }

    private static void server(int code, String answer, Try t) throws Exception {
        List<String> asked = new ArrayList<>(); HttpServer s = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        s.createContext("/", x -> {
            String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8); asked.add(x.getRequestHeaders().getFirst("x-api-key") + "|" + x.getRequestHeaders().getFirst("x-goog-api-key") + "|" + x.getRequestHeaders().getFirst("anthropic-beta") + "|" + body);
            byte[] b = answer.getBytes(StandardCharsets.UTF_8); x.sendResponseHeaders(code == 4002 && body.contains("fallbacks") ? 400 : code == 4002 ? 200 : code, b.length); x.getResponseBody().write(b); x.close();
        });
        s.start();
        try { t.run("http://127.0.0.1:" + s.getAddress().getPort() + "/v1", asked); } finally { s.stop(0); }
    }

    private static String claude(String text) { return Json.write(Json.map("stop_reason", "end_turn", "content", java.util.Arrays.asList(Json.map("type", "thinking", "thinking", ""), Json.map("type", "text", "text", text)))); }
    private static final String GOOD = "{\"worth\":true,\"photos\":[{\"left\":100,\"top\":200,\"right\":420,\"bottom\":440,\"tip\":\"Zoom in on the \\u201cred\\u201d door\",\"why\":\"One bright thing on a plain wall.\"},{\"left\":101,\"top\":200,\"right\":420,\"bottom\":440,\"tip\":\"Same\",\"why\":\"\"},{\"left\":0,\"top\":0,\"right\":675,\"bottom\":900,\"tip\":\"All of it\",\"why\":\"Wide.\"}]}";

    @Test public void claudeAnswerIsRead() throws Exception {
        server(200, claude(GOOD), (at, asked) -> {
            SceneAi.Answer a = new SceneAi(SceneAi.Service.CLAUDE, " k-1 ", "", at).look(JPEG, 675, 900); assertTrue(a.worth); assertEquals(2, a.ideas.size()); assertEquals("Zoom in on the \u201cred\u201d door", a.ideas.get(0).tip); Box f = a.ideas.get(0).frame;
            assertEquals(4 / 3., f.w() / f.h(), 1e-6); assertTrue(asked.get(0).startsWith("k-1|null|server-side-fallback")); Object q = Json.read(asked.get(0).split("\\|", 4)[3]);
            assertEquals("AQID", Json.get(q, "messages", 0, "content", 0, "source", "data")); assertEquals("json_schema", Json.get(q, "output_config", "format", "type")); assertEquals("claude-opus-5-6", Json.get(q, "model"));
        });
    }

    @Test public void anAccountWithoutTheSafetyNetStillWorks() throws Exception {
        server(4002, claude(GOOD), (at, asked) -> { assertEquals(2, new SceneAi(SceneAi.Service.CLAUDE, "k", "", at).look(JPEG, 675, 900).ideas.size()); assertEquals(2, asked.size()); assertFalse(asked.get(1).contains("fallbacks")); });
    }

    @Test public void geminiAnswerIsRead() throws Exception {
        String t = Json.write(Json.map("candidates", Collections.singletonList(Json.map("finishReason", "STOP", "content", Json.map("parts", Collections.singletonList(Json.map("text", "```json\n" + GOOD + "\n```")))))));
        server(200, t, (at, asked) -> { assertEquals(2, new SceneAi(SceneAi.Service.GEMINI, "g", null, at).look(JPEG, 675, 900).ideas.size()); assertTrue(asked.get(0).startsWith("null|g|null|")); });
    }

    @Test public void troubleIsSaidPlainly() throws Exception {
        Object[][] cases = {{401, "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\"}}", "didn't accept the key", true}, {402, "{}", "no credit", true}, {429, "{}", "limit", false}, {529, "oops", "busy", false}, {404, "{}", "doesn't know the model", true},
            {200, "{\"stop_reason\":\"refusal\",\"content\":[]}", "wouldn't look", false}, {200, "{\"stop_reason\":\"max_tokens\",\"content\":[]}", "cut short", false}, {200, claude("{\"worth\":true,\"photos\":[]}"), "didn't point", false}, {200, claude("no idea"), "make sense", false}, {200, "<html>", "make sense", false}};
        for (Object[] c : cases) server((Integer) c[0], (String) c[1], (at, asked) -> {
            try { new SceneAi(SceneAi.Service.CLAUDE, "k", "", at).look(JPEG, 675, 900); fail(c[2] + ""); } catch (SceneAi.Trouble e) { assertTrue(e.getMessage(), e.getMessage().contains((String) c[2])); assertEquals(c[3], e.theirs); }
        });
        try { new SceneAi(SceneAi.Service.CLAUDE, "k", "", "http://127.0.0.1:1/").look(JPEG, 9, 9); fail(); } catch (SceneAi.Trouble e) { assertTrue(e.getMessage().contains("No connection")); }
        try { new SceneAi(SceneAi.Service.CLAUDE, "k\nx", "", "http://127.0.0.1:1/").look(JPEG, 9, 9); fail(); } catch (SceneAi.Trouble e) { assertTrue(e.theirs); }
    }

    @Test public void oddFramesAreRepaired() {
        double[][] odd = {{-50, -50, 5000, 5000}, {600, 800, 100, 100}, {300, 300, 310, 312}, {0, 0, 675, 60}, {660, 880, 675, 900}};
        for (double[] o : odd) { Box f = SceneAi.frame(Json.map("left", o[0], "top", o[1], "right", o[2], "bottom", o[3]), 675, 900); assertNotNull(f); assertTrue(f + "", f.x0 >= -1e-6 && f.y0 >= -1e-6 && f.x1 <= 675.001 && f.y1 <= 900.001 && Math.min(f.w(), f.h()) > 60); }
        assertEquals(null, SceneAi.frame(Json.map("left", "a"), 675, 900));
    }

    @Test public void jsonSurvivesARoundTrip() {
        String s = "{\"a\":[1,2.5,-3e2,true,null],\"b\":{\"c\":\"x\\n\\\"\\u00e9\"}}"; assertEquals(Json.read(s), Json.read(Json.write(Json.read(s))));
        for (String b : new String[] {"", "{", "[1,", "{\"a\"}", "tru", "\"a", "[1]x", "{\"a\":\"\\u00g0\"}"}) try { Json.read(b); fail(b); } catch (IllegalArgumentException e) { /* expected */ }
    }
}
