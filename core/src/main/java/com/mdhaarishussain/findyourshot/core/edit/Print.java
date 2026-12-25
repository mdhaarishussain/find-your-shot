package com.mdhaarishussain.findyourshot.core.edit;

/** The paper around a finished photo, and the date in its corner the way film cameras wrote it. The photo itself keeps every pixel: the paper is added around it. */
public final class Print {
    public enum Paper { NONE, THIN, WIDE, CARD }
    public Paper paper = Paper.NONE;
    /** Black paper instead of white. */
    public boolean dark;
    public boolean date;

    public Print copy() { Print p = new Print(); p.paper = paper; p.dark = dark; p.date = date; return p; }
    public boolean untouched() { return paper == Paper.NONE && !date; }

    /** How much paper there is on the left, top, right and bottom of a photo of this size, in its own pixels. A card has room to write on underneath. */
    public int[] margins(int w, int h) {
        double s = Math.min(w, h) * .6 + Math.max(w, h) * .4; int a = (int) Math.round(s * (paper == Paper.THIN ? .028 : paper == Paper.WIDE ? .085 : paper == Paper.CARD ? .055 : 0));
        return new int[] {a, a, a, paper == Paper.CARD ? (int) Math.round(s * .2) : a};
    }

    /** The colour of the paper, packed the way Android wants it. Not quite white and not quite black, as paper is. */
    public int ink() { return dark ? 0xff121211 : 0xfffaf9f5; }

    @Override public boolean equals(Object o) { return o instanceof Print && ((Print) o).paper == paper && ((Print) o).dark == dark && ((Print) o).date == date; }
    @Override public int hashCode() { return paper.ordinal() * 4 + (dark ? 2 : 0) + (date ? 1 : 0); }

    // ---- the date ----

    /** The date as the numbers on a film camera's back, drawn here stroke by stroke, so no font is needed. Straight alpha, packed the way Android wants it. */
    public static final class Stamp {
        public final int w, h; public final int[] px;
        /** Where its upper left corner lies in the finished photo. */
        public final int x, y;

        /** @param when a date the way a photo writes it, 2026:12:25 and maybe a time @param photoW size of the finished photo without its paper */
        public Stamp(String when, int photoW, int photoH) {
            String s = "'" + when.substring(2, 4) + " " + Integer.parseInt(when.substring(5, 7)) + " " + Integer.parseInt(when.substring(8, 10)); double tall = Math.max(8, Math.max(photoW, photoH) * .026), air = .42; double wide = 0; for (char c : s.toCharArray()) wide += step(c);
            w = (int) Math.ceil((wide - .2 + 2 * air) * tall); h = (int) Math.ceil((1 + 2 * air) * tall); px = new int[w * h]; x = (int) Math.round(photoW - photoW * .055 - w + air * tall); y = (int) Math.round(photoH - photoH * .05 - h + air * tall);
            float[] near = new float[w * h]; java.util.Arrays.fill(near, 9); double at = air;
            for (char c : s.toCharArray()) {
                for (double[] l : strokes(c)) {
                    int x0 = (int) Math.max(0, (at + Math.min(l[0], l[2]) - air) * tall), x1 = (int) Math.min(w - 1, (at + Math.max(l[0], l[2]) + air + .1) * tall), y0 = (int) Math.max(0, (Math.min(l[1], l[3])) * tall), y1 = (int) Math.min(h - 1, (Math.max(l[1], l[3]) + 2 * air) * tall);
                    for (int j = y0; j <= y1; j++) for (int i = x0; i <= x1; i++) { double v = (j + .5) / tall - air, u = (i + .5) / tall - at - (1 - v) * .09, dx = l[2] - l[0], dy = l[3] - l[1], t = Math.max(0, Math.min(1, ((u - l[0]) * dx + (v - l[1]) * dy) / Math.max(1e-9, dx * dx + dy * dy))); near[j * w + i] = Math.min(near[j * w + i], (float) Math.hypot(u - l[0] - t * dx, v - l[1] - t * dy)); }
                }
                at += step(c);
            }
            // A hot middle, an orange edge, and a little light around it.
            float hair = (float) (.75 / tall);
            for (int i = 0; i < px.length; i++) { float d = near[i], core = 1 - Develop.smooth(.058f - hair, .058f + hair, d), hot = 1 - Develop.smooth(0, .06f, d), halo = .42f * (float) Math.exp(-d * d / (2 * .11 * .11)), a = core + (1 - core) * halo; px[i] = Math.round(a * 255) << 24 | 255 << 16 | Math.round((96 + 92 * hot * core + 30 * core)) << 8 | Math.round(24 + 86 * hot * core); }
        }

        private static double step(char c) { return c == '\'' ? .26 : c == ' ' ? .34 : .76; }
        /** Which of the seven bars each number lights: top, upper left, upper right, middle, lower left, lower right, bottom. */
        private static final int[] LIT = {0b1110111, 0b0010010, 0b1011101, 0b1011011, 0b0111010, 0b1101011, 0b1101111, 0b1010010, 0b1111111, 0b1111011};
        private static final double[][] BARS = {{.10, .05, .46, .05}, {.05, .11, .05, .44}, {.51, .11, .51, .44}, {.10, .5, .46, .5}, {.05, .56, .05, .89}, {.51, .56, .51, .89}, {.10, .95, .46, .95}};
        private static double[][] strokes(char c) {
            if (c == '\'') return new double[][] {{.05, .04, .05, .2}}; if (c == ' ') return new double[0][];
            java.util.List<double[]> l = new java.util.ArrayList<>(); for (int i = 0; i < 7; i++) if ((LIT[c - '0'] >> 6 - i & 1) == 1) l.add(BARS[i]); return l.toArray(new double[0][]);
        }

        /** Lays it over some rows of the finished photo, four bytes a pixel. @param top the first of these rows @param rowW width of the photo */
        public void onto(byte[] rgba, int rowW, int top, int rows) {
            for (int j = Math.max(top, y); j < Math.min(top + rows, y + h); j++) for (int i = Math.max(0, -x); i < Math.min(w, rowW - x); i++) {
                int p = px[(j - y) * w + i], a = p >>> 24; if (a == 0) continue; int k = ((j - top) * rowW + x + i) * 4;
                for (int q = 0; q < 3; q++) { int was = rgba[k + q] & 255; rgba[k + q] = (byte) ((was * (255 - a) + (p >> 16 - 8 * q & 255) * a + 127) / 255); }
            }
        }
    }

    /** Lays the paper around a photo that arrives in strips, and passes it on in strips of its own. */
    public static final class Sheet {
        private final JpegWriter to; private final int[] m; private final int w, across, rows; private final byte[] held; private final byte[] line; private int full;
        /** @param rows how many rows to pass on at a time, a multiple of 8 */
        public Sheet(JpegWriter to, Print p, int w, int h, int rows) throws java.io.IOException {
            this.to = to; this.w = w; this.rows = rows; m = p.margins(w, h); across = w + m[0] + m[2]; boolean any = m[0] + m[1] + m[2] + m[3] > 0; held = any ? new byte[across * rows * 4] : null; line = new byte[any ? across * 4 : 0]; int c = p.ink();
            for (int i = 0; i < line.length; i += 4) { line[i] = (byte) (c >> 16); line[i + 1] = (byte) (c >> 8); line[i + 2] = (byte) c; line[i + 3] = -1; }
            for (int i = 0; i < m[1]; i++) line(null, 0);
        }
        /** The next rows of the photo itself. */
        public void strip(byte[] rgba, int n) throws java.io.IOException { if (held == null) to.strip(rgba, n); else for (int i = 0; i < n; i++) line(rgba, i * w * 4); }
        /** The paper underneath, and whatever is still held. */
        public void finish() throws java.io.IOException { if (held != null) { for (int i = 0; i < m[3]; i++) line(null, 0); if (full > 0) to.strip(held, full); full = 0; } to.finish(); }
        private void line(byte[] from, int at) throws java.io.IOException {
            System.arraycopy(line, 0, held, full * line.length, line.length); if (from != null) System.arraycopy(from, at, held, full * line.length + m[0] * 4, w * 4);
            if (++full == rows) { to.strip(held, rows); full = 0; }
        }
    }

    /** Whether a photo's date can be written: it has one, and it isn't the empty date of a camera whose clock was never set. */
    public static boolean dated(String when) { return when != null && when.matches("(19|20)\\d\\d:(0[1-9]|1[0-2]):(0[1-9]|[12]\\d|3[01]).*"); }
}
