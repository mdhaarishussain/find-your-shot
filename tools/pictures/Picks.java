package com.mdhaarishussain.findyourshot.core;
import java.io.*; import java.nio.*; import java.util.*; import javax.imageio.ImageIO; import java.awt.image.BufferedImage;
/**
 * Runs the app's own finder on .png pictures and writes what it said about each into a .json file beside it. models.py answers for
 * the three models, which have to be in the folder models.
 *     javac -d out core/src/main/java/com/mdhaarishussain/findyourshot/core/*.java tools/pictures/Picks.java
 *     java -cp out com.mdhaarishussain.findyourshot.core.Picks tools/pictures/models.py SCENES/*.png
 */
public final class Picks {
    static DataInputStream in; static DataOutputStream out;
    static void put(float[] v, int... shape) throws IOException { out.writeInt(shape.length); for (int s : shape) out.writeInt(s); ByteBuffer b = ByteBuffer.allocate(v.length * 4); b.asFloatBuffer().put(v); out.write(b.array()); }
    static float[] get() throws IOException { out.flush(); int n = in.readInt(); byte[] b = new byte[n * 4]; in.readFully(b); float[] v = new float[n]; ByteBuffer.wrap(b).asFloatBuffer().get(v); return v; }
    static float[] crops;
    public static void main(String[] a) throws Exception {
        Process p = new ProcessBuilder("python3", a[0]).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        in = new DataInputStream(new BufferedInputStream(p.getInputStream())); out = new DataOutputStream(new BufferedOutputStream(p.getOutputStream()));
        Finder.Models m = new Finder.Models() {
            public float[] crops(float[] x, int w, int h, float[] b) { try { out.writeInt(0); put(x, 1, 3, h, w); put(b, b.length / 4, 4); return crops = get(); } catch (IOException e) { throw new RuntimeException(e); } }
            public float[] things(float[] x, int s) { try { out.writeInt(1); put(x, 1, 3, s, s); return get(); } catch (IOException e) { throw new RuntimeException(e); } }
            public float rating(float[] x) { try { out.writeInt(2); put(x, 1, 3, 224, 224); return get()[0]; } catch (IOException e) { throw new RuntimeException(e); } }
        };
        for (String f : Arrays.copyOfRange(a, 1, a.length)) {
            BufferedImage i = ImageIO.read(new File(f)); int w = i.getWidth(), h = i.getHeight(); Rgb full = Rgb.fromArgb(i.getRGB(0, 0, w, h, null, 0, w), w, h);
            Finder.Result r = Finder.find(full, m); Rgb q = full.fit(Finder.SCAN_SIDE); Frames fr = new Frames(q.w, q.h); double[] v = Finder.total(fr, crops, new Rules(fr.boxes, r.things, q.w, q.h), q.w, q.h);
            try (PrintWriter o = new PrintWriter(f.replace(".png", ".json"))) {
                o.printf(Locale.ROOT, "{\"w\":%d,\"h\":%d,\"rating\":%.3f,\"worth\":%b,\"compared\":%d,\"ideas\":[", w, h, r.rating, r.worth, r.compared);
                for (int k = 0; k < r.ideas.size(); k++) { Idea d = r.ideas.get(k); o.printf(Locale.ROOT, "%s{\"box\":[%.1f,%.1f,%.1f,%.1f],\"tip\":\"%s\",\"why\":\"%s\"}", k == 0 ? "" : ",", d.frame.x0, d.frame.y0, d.frame.x1, d.frame.y1, d.tip, d.why); }
                o.print("],\"things\":[");
                for (int k = 0; k < r.things.size(); k++) { Thing t = r.things.get(k); o.printf(Locale.ROOT, "%s{\"name\":\"%s\",\"sure\":%.2f,\"box\":[%.1f,%.1f,%.1f,%.1f]}", k == 0 ? "" : ",", t.name, t.sure, t.box.x0 * w / q.w, t.box.y0 * h / q.h, t.box.x1 * w / q.w, t.box.y1 * h / q.h); }
                o.print("],\"frames\":["); double u = (double) w / q.w;
                for (int k = 0; k < v.length; k++) { Box b = fr.boxes.get(k); o.printf(Locale.ROOT, "%s[%.0f,%.0f,%.0f,%.0f,%.3f,%.3f]", k == 0 ? "" : ",", b.x0 * u, b.y0 * u, b.x1 * u, b.y1 * u, v[k], crops[k]); }
                o.println("]}");
            }
            System.out.printf(Locale.ROOT, "%s | %.2f %b | %s | %s | %s%n", new File(f).getName(), r.rating, r.worth, r.ideas.get(0).tip, r.ideas.get(0).why, r.things.size() > 5 ? r.things.subList(0, 5) : r.things);
        }
        out.close(); p.waitFor();
    }
}
