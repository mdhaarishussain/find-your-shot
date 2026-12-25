package com.mdhaarishussain.findyourshot.core.edit;

import java.io.IOException;
import java.io.InputStream;

/** Carries over what a photo says about itself (when, where, which camera) into the finished copy. */
public final class Exif {
    private Exif() {}

    /** The Exif block of a JPEG, starting with the letters Exif, or null when there is none. Reads no further than it must. */
    public static byte[] from(InputStream in) throws IOException {
        if (in.read() != 0xff || in.read() != 0xd8) return null;
        while (true) {
            int a = in.read(); if (a != 0xff) return null;
            int kind = in.read(); while (kind == 0xff) kind = in.read();
            if (kind < 0 || kind == 0xda || kind == 0xd9) return null;
            int n = (in.read() << 8 | in.read()) - 2; if (n < 0) return null;
            byte[] b = new byte[n]; int at = 0; while (at < n) { int k = in.read(b, at, n - at); if (k < 0) return null; at += k; }
            if (kind == 0xe1 && n > 14 && b[0] == 'E' && b[1] == 'x' && b[2] == 'i' && b[3] == 'f') return b;
        }
    }

    /** Which way up the picture is stored: 1 to 8, 1 when it doesn't say. */
    public static int orientation(byte[] e) { int at = e == null ? -1 : find(e, dir(e, 0), 0x0112); if (at < 0) return 1; int v = two(e, at + 8); return v >= 1 && v <= 8 ? v : 1; }

    /** When the photo was taken, as it is written there (2026:12:25 18:04:09), or null. */
    public static String date(byte[] e) {
        int first = dir(e, 0), sub = find(e, first, 0x8769), in = sub < 0 ? -1 : dir(e, four(e, sub + 8)), at = find(e, in, 0x9003); if (at < 0) at = find(e, in, 0x9004); if (at < 0) at = find(e, first, 0x0132); if (at < 0) return null;
        long v = 6 + (four(e, at + 8) & 0xffffffffL); return v + 19 > e.length ? null : new String(e, (int) v, 19, java.nio.charset.StandardCharsets.US_ASCII);
    }

    /** The same block for a finished copy: upright, with its new size, and without the small preview of the old picture. */
    public static byte[] finished(byte[] old, int w, int h) {
        if (old == null) return null;
        byte[] e = old.clone(); int first = dir(e, 0); if (first < 0) return null;
        int at = find(e, first, 0x0112); if (at >= 0) put(e, at, 1);
        for (int[] t : new int[][] {{0x0100, w}, {0x0101, h}}) { at = find(e, first, t[0]); if (at >= 0) put(e, at, t[1]); }
        int sub = find(e, first, 0x8769); if (sub >= 0) { int d = dir(e, four(e, sub + 8)); for (int[] t : new int[][] {{0xa002, w}, {0xa003, h}}) { at = d < 0 ? -1 : find(e, d, t[0]); if (at >= 0) put(e, at, t[1]); } }
        // Android blanks the place in a photo that it hands to an app without the permission for places. A place of nothing but zeros would read as a spot in the sea.
        int gps = find(e, first, 0x8825); if (gps >= 0 && !place(e, dir(e, four(e, gps + 8)))) { int n = two(e, first), last = first + 2 + (n - 1) * 12; if (last + 16 <= e.length) { System.arraycopy(e, gps + 12, e, gps, last - gps + 4); two(e, first, n - 1); } }           // the pointer to the next list moves along
        // The copy is in ordinary sRGB, whatever the camera used.
        sub = find(e, first, 0x8769); int in = sub < 0 ? -1 : dir(e, four(e, sub + 8)); at = find(e, in, 0xa001); if (at >= 0) put(e, at, 1);
        int other = find(e, in, 0xa005); at = other < 0 ? -1 : find(e, dir(e, four(e, other + 8)), 1); if (at >= 0 && e[at + 8] == 'R' && e[at + 9] == '0' && e[at + 10] == '3') { e[at + 9] = '9'; e[at + 10] = '8'; }
        int end = first + 2 + two(e, first) * 12;
        if (end + 4 <= e.length) {
            // The small preview shows the photo from before the cut, so it is wiped and not only unlinked.
            int small = four(e, end) == 0 ? -1 : dir(e, four(e, end)), a = find(e, small, 0x0201), n = find(e, small, 0x0202);
            if (a >= 0 && n >= 0) { long from = 6L + (four(e, a + 8) & 0xffffffffL), to = Math.min(e.length, from + (four(e, n + 8) & 0xffffffffL)); for (long i = Math.max(from, 14); i < to; i++) e[(int) i] = 0; }
            for (int i = 0; i < 4; i++) e[end + i] = 0;
        }
        return e;
    }

    /** Whether a photo says where it was taken. */
    public static boolean hasPlace(byte[] e) { int at = e == null ? -1 : find(e, dir(e, 0), 0x8825); return at >= 0 && place(e, dir(e, four(e, at + 8))); }

    private static boolean place(byte[] e, int dir) {
        int side = find(e, dir, 1), at = find(e, dir, 2); if (side < 0 || at < 0 || e[side + 8] != 'N' && e[side + 8] != 'S') return false;
        int v = 6 + four(e, at + 8); return v > 6 && v + 24 <= e.length && four(e, v + 4) != 0;
    }

    private static boolean small(byte[] e) { return e[6] == 'I'; }
    private static int two(byte[] e, int i) { if (i < 0 || i + 2 > e.length) return 0; int a = e[i] & 255, b = e[i + 1] & 255; return small(e) ? b << 8 | a : a << 8 | b; }
    private static int four(byte[] e, int i) { return small(e) ? two(e, i + 2) << 16 | two(e, i) : two(e, i) << 16 | two(e, i + 2); }

    /** Where a list of entries starts. @param at its offset as the file counts it, or 0 for the first one */
    private static int dir(byte[] e, int at) {
        if (e == null || e.length < 16 || !(e[6] == 'I' && e[7] == 'I' || e[6] == 'M' && e[7] == 'M')) return -1;
        int d = 6 + (at == 0 ? four(e, 10) : at); return d < 14 || d + 2 > e.length || d + 2 + two(e, d) * 12 > e.length ? -1 : d;
    }

    private static int find(byte[] e, int dir, int tag) { if (dir < 0) return -1; int n = two(e, dir); for (int i = 0; i < n; i++) if (two(e, dir + 2 + i * 12) == tag) return dir + 2 + i * 12; return -1; }

    private static void two(byte[] e, int at, int v) { e[at] = (byte) (small(e) ? v : v >> 8); e[at + 1] = (byte) (small(e) ? v >> 8 : v); }

    private static void put(byte[] e, int at, int v) {
        int kind = two(e, at + 2);
        if (kind == 3) two(e, at + 8, v);
        else if (kind == 4) for (int i = 0; i < 4; i++) e[at + 8 + i] = (byte) (v >> (small(e) ? i : 3 - i) * 8);
    }
}
