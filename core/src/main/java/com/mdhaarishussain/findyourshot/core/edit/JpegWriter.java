package com.mdhaarishussain.findyourshot.core.edit;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Writes a JPEG strip by strip, so that a photo of 50 or 100 million pixels can be saved without ever being in memory as a whole. Colour is kept at
 * full resolution. Each row of blocks ends with a restart mark, which lets several rows be packed at the same time.
 */
public final class JpegWriter implements AutoCloseable {
    private static final int[] LUMA = {16, 11, 10, 16, 24, 40, 51, 61, 12, 12, 14, 19, 26, 58, 60, 55, 14, 13, 16, 24, 40, 57, 69, 56, 14, 17, 22, 29, 51, 87, 80, 62, 18, 22, 37, 56, 68, 109, 103, 77, 24, 35, 55, 64, 81, 104, 113, 92, 49, 64, 78, 87, 103, 121, 120, 101, 72, 92, 95, 98, 112, 100, 103, 99};
    private static final int[] CHROMA = {17, 18, 24, 47, 99, 99, 99, 99, 18, 21, 26, 66, 99, 99, 99, 99, 24, 26, 56, 99, 99, 99, 99, 99, 47, 66, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99};
    private static final int[] ZIG = {0, 1, 8, 16, 9, 2, 3, 10, 17, 24, 32, 25, 18, 11, 4, 5, 12, 19, 26, 33, 40, 48, 41, 34, 27, 20, 13, 6, 7, 14, 21, 28, 35, 42, 49, 56, 57, 50, 43, 36, 29, 22, 15, 23, 30, 37, 44, 51, 58, 59, 52, 45, 38, 31, 39, 46, 53, 60, 61, 54, 47, 55, 62, 63};
    // The standard code tables of the JPEG specification, annex K.3
    private static final int[][] COUNT = {{0, 1, 5, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0}, {0, 2, 1, 3, 3, 2, 4, 3, 5, 5, 4, 4, 0, 0, 1, 0x7d}, {0, 3, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0}, {0, 2, 1, 2, 4, 4, 3, 4, 7, 5, 4, 4, 0, 1, 2, 0x77}};
    private static final String[] VALUE = {"000102030405060708090a0b",
        "01020300041105122131410613516107227114328191a1082342b1c11552d1f02433627282090a161718191a25262728292a3435363738393a434445464748494a535455565758595a636465666768696a737475767778797a838485868788898a92939495969798999aa2a3a4a5a6a7a8a9aab2b3b4b5b6b7b8b9bac2c3c4c5c6c7c8c9cad2d3d4d5d6d7d8d9dae1e2e3e4e5e6e7e8e9eaf1f2f3f4f5f6f7f8f9fa",
        "000102030405060708090a0b",
        "0001020311040521310612415107617113223281081442 91a1b1c109233352f0156272d10a162434e125f11718191a262728292a35363738393a434445464748494a535455565758595a636465666768696a737475767778797a82838485868788898a92939495969798999aa2a3a4a5a6a7a8a9aab2b3b4b5b6b7b8b9bac2c3c4c5c6c7c8c9cad2d3d4d5d6d7d8d9dae2e3e4e5e6e7e8e9eaf2f3f4f5f6f7f8f9fa".replace(" ", "")};
    private static final int[][] CODE = new int[4][256], SIZE = new int[4][256];
    static {
        for (int t = 0; t < 4; t++) for (int len = 1, code = 0, k = 0; len <= 16; len++, code <<= 1) for (int i = 0; i < COUNT[t][len - 1]; i++, k++, code++) { int v = Integer.parseInt(VALUE[t].substring(k * 2, k * 2 + 2), 16); CODE[t][v] = code; SIZE[t][v] = len; }
    }

    private final OutputStream out; private final int w, h, across; private final int[][] quant = new int[2][64]; private final float[][] scale = new float[2][64];
    private final ExecutorService hands; private final int threads; private int row; private int written;

    /** @param quality 1 to 100 @param exif the whole Exif block to carry over, or null */
    public JpegWriter(OutputStream out, int w, int h, int quality, byte[] exif, int threads) throws IOException {
        if (w < 1 || h < 1 || w > 65500 || h > 65500) throw new IOException("A JPEG can't be " + w + " x " + h);
        this.out = out; this.w = w; this.h = h; this.threads = Math.max(1, threads); across = (w + 7) / 8; hands = this.threads > 1 ? Executors.newFixedThreadPool(this.threads) : null; int q = Math.max(1, Math.min(100, quality)), s = q < 50 ? 5000 / q : 200 - q * 2;
        double[] k = new double[8]; for (int i = 0; i < 8; i++) k[i] = i == 0 ? 1 : Math.cos(i * Math.PI / 16) * Math.sqrt(2);
        for (int t = 0; t < 2; t++) for (int i = 0; i < 64; i++) { quant[t][i] = Math.max(1, Math.min(255, ((t == 0 ? LUMA : CHROMA)[i] * s + 50) / 100)); scale[t][i] = (float) (1 / (quant[t][i] * k[i / 8] * k[i % 8] * 8)); }
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); two(b, 0xffd8);
        if (exif != null && exif.length <= 65533) { two(b, 0xffe1); two(b, exif.length + 2); b.write(exif, 0, exif.length); }
        else { two(b, 0xffe0); two(b, 16); for (int v : new int[] {'J', 'F', 'I', 'F', 0, 1, 1, 0, 0, 1, 0, 1, 0, 0}) b.write(v); }
        for (int t = 0; t < 2; t++) { two(b, 0xffdb); two(b, 67); b.write(t); for (int i = 0; i < 64; i++) b.write(quant[t][ZIG[i]]); }
        two(b, 0xffc0); two(b, 17); b.write(8); two(b, h); two(b, w); b.write(3); for (int c = 0; c < 3; c++) { b.write(c + 1); b.write(0x11); b.write(c == 0 ? 0 : 1); }
        for (int t = 0; t < 4; t++) { two(b, 0xffc4); two(b, 19 + VALUE[t].length() / 2); b.write((t & 1) << 4 | t >> 1); for (int v : COUNT[t]) b.write(v); for (int i = 0; i < VALUE[t].length(); i += 2) b.write(Integer.parseInt(VALUE[t].substring(i, i + 2), 16)); }
        two(b, 0xffdd); two(b, 4); two(b, across); two(b, 0xffda); two(b, 12); b.write(3); for (int c = 0; c < 3; c++) { b.write(c + 1); b.write(c == 0 ? 0 : 0x11); } b.write(0); b.write(63); b.write(0); b.writeTo(out);
    }

    private static void two(java.io.ByteArrayOutputStream b, int v) { b.write(v >> 8); b.write(v); }

    /** Adds the next rows. Their number must be a multiple of 8, except for the last strip. @param rgba four bytes a pixel, no gaps */
    public void strip(final byte[] rgba, int rows) throws IOException {
        if (row + rows > h || rows % 8 != 0 && row + rows != h) throw new IOException("Strip of " + rows + " rows doesn't fit at row " + row);
        List<Future<Pack>> jobs = new ArrayList<>(); int n = (rows + 7) / 8;
        for (int i = 0; i < n; i++) {
            final int y = i * 8, high = rows;
            if (hands == null) { pack(rgba, y, high, new Pack()).to(this); continue; }
            jobs.add(hands.submit(() -> pack(rgba, y, high, new Pack())));
        }
        try { for (Future<Pack> f : jobs) f.get().to(this); } catch (ExecutionException e) { throw new IOException(e.getCause()); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("Stopped"); }
        row += rows;
    }

    /** Finishes the file. The stream itself stays open. */
    public void finish() throws IOException { if (row != h) throw new IOException("Only " + row + " of " + h + " rows came"); out.write(0xff); out.write(0xd9); out.flush(); }
    @Override public void close() { if (hands != null) hands.shutdownNow(); }

    private static final class Pack {
        byte[] b = new byte[1 << 16]; int n; long bits; int held;
        void put(int code, int size) {
            bits = bits << size | code & (1L << size) - 1; held += size;
            while (held >= 8) { int v = (int) (bits >> held - 8) & 255; if (n + 2 > b.length) b = java.util.Arrays.copyOf(b, b.length * 2); b[n++] = (byte) v; if (v == 255) b[n++] = 0; held -= 8; }
        }
        void to(JpegWriter j) throws IOException { if (j.written > 0) { j.out.write(0xff); j.out.write(0xd0 + (j.written - 1 & 7)); } j.out.write(b, 0, n); j.written++; }
    }

    private Pack pack(byte[] p, int y0, int rows, Pack o) {
        float[][] f = new float[3][64]; int[] last = new int[3];
        for (int bx = 0; bx < across; bx++) {
            for (int y = 0; y < 8; y++) {
                int line = Math.min(rows - 1, y0 + y) * w;
                for (int x = 0; x < 8; x++) {
                    int i = (line + Math.min(w - 1, bx * 8 + x)) * 4, k = y * 8 + x; float r = p[i] & 255, g = p[i + 1] & 255, b = p[i + 2] & 255;
                    f[0][k] = .299f * r + .587f * g + .114f * b - 128; f[1][k] = -.168736f * r - .331264f * g + .5f * b; f[2][k] = .5f * r - .418688f * g - .081312f * b;
                }
            }
            for (int c = 0; c < 3; c++) last[c] = block(f[c], c == 0 ? 0 : 1, last[c], o);
        }
        if (o.held > 0) o.put(0x7f, 7);
        o.held = 0; return o;
    }

    private int block(float[] f, int t, int before, Pack o) {
        for (int i = 0; i < 64; i += 8) turn(f, i, 1);
        for (int i = 0; i < 8; i++) turn(f, i, 8);
        float[] s = scale[t]; int dc = Math.round(f[0] * s[0]), d = dc - before, n = size(d); o.put(CODE[t * 2][n], SIZE[t * 2][n]); if (n > 0) o.put(d < 0 ? d - 1 : d, n);
        int zeros = 0; int[] code = CODE[t * 2 + 1], len = SIZE[t * 2 + 1];
        for (int k = 1; k < 64; k++) {
            int i = ZIG[k], v = Math.round(f[i] * s[i]);
            if (v == 0) { zeros++; continue; }
            while (zeros > 15) { o.put(code[0xf0], len[0xf0]); zeros -= 16; }
            n = size(v); int sym = zeros << 4 | n; o.put(code[sym], len[sym]); o.put(v < 0 ? v - 1 : v, n); zeros = 0;
        }
        if (zeros > 0) o.put(code[0], len[0]);
        return dc;
    }

    private static int size(int v) { return 32 - Integer.numberOfLeadingZeros(Math.abs(v)); }

    /** Eight values into waves (Arai, Agui and Nakajima); the missing factors are in {@link #scale}. */
    private static void turn(float[] f, int i, int s) {
        float a = f[i] + f[i + 7 * s], h = f[i] - f[i + 7 * s], b = f[i + s] + f[i + 6 * s], g = f[i + s] - f[i + 6 * s], c = f[i + 2 * s] + f[i + 5 * s], x = f[i + 2 * s] - f[i + 5 * s], d = f[i + 3 * s] + f[i + 4 * s], e = f[i + 3 * s] - f[i + 4 * s];
        float p = a + d, q = a - d, r = b + c, t = b - c; f[i] = p + r; f[i + 4 * s] = p - r; float z = (t + q) * .707106781f; f[i + 2 * s] = q + z; f[i + 6 * s] = q - z;
        p = e + x; r = x + g; t = g + h; float z5 = (p - t) * .382683433f, z2 = .541196100f * p + z5, z4 = 1.306562965f * t + z5, z3 = r * .707106781f, u = h + z3, v = h - z3;
        f[i + 5 * s] = v + z2; f[i + 3 * s] = v - z2; f[i + s] = u + z4; f[i + 7 * s] = u - z4;
    }
}
