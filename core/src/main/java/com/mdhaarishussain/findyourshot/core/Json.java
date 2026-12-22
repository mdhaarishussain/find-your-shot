package com.mdhaarishussain.findyourshot.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Just enough JSON to ask a question and read the answer, with no library. */
public final class Json {
    private final String s; private int i;
    private Json(String s) { this.s = s; }

    /** Objects become Map, arrays List, numbers Double. Throws IllegalArgumentException on anything malformed. */
    public static Object read(String text) {
        Json j = new Json(text); Object v = j.value(0); j.space();
        if (j.i != text.length()) throw j.bad();
        return v;
    }

    public static String write(Object v) { StringBuilder b = new StringBuilder(); put(b, v); return b.toString(); }

    /** Steps through maps and lists: get(x, "content", 0, "text"). Null when any step is missing. */
    public static Object get(Object v, Object... path) {
        for (Object p : path) {
            if (p instanceof String && v instanceof Map) v = ((Map<?, ?>) v).get(p);
            else if (p instanceof Integer && v instanceof List && (Integer) p < ((List<?>) v).size()) v = ((List<?>) v).get((Integer) p);
            else return null;
        }
        return v;
    }

    /** map("a", 1, "b", 2) */
    public static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int k = 0; k < kv.length; k += 2) m.put((String) kv[k], kv[k + 1]);
        return m;
    }

    private static void put(StringBuilder b, Object v) {
        if (v == null) b.append("null");
        else if (v instanceof String) quote(b, (String) v);
        else if (v instanceof Map) {
            String c = "{";
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) { b.append(c); quote(b, (String) e.getKey()); b.append(':'); put(b, e.getValue()); c = ","; }
            b.append(c.equals("{") ? "{}" : "}");
        } else if (v instanceof List) {
            String c = "[";
            for (Object e : (List<?>) v) { b.append(c); put(b, e); c = ","; }
            b.append(c.equals("[") ? "[]" : "]");
        } else b.append(v);
    }

    private static void quote(StringBuilder b, String t) {
        b.append('"');
        for (int k = 0; k < t.length(); k++) {
            char c = t.charAt(k);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c < 32) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        b.append('"');
    }

    private IllegalArgumentException bad() { return new IllegalArgumentException("Not JSON at " + i); }
    private void space() { while (i < s.length() && " \t\r\n".indexOf(s.charAt(i)) >= 0) i++; }
    private boolean eat(char c) { space(); if (i < s.length() && s.charAt(i) == c) { i++; return true; } return false; }

    private Object value(int depth) {
        space();
        if (i >= s.length() || depth > 60) throw bad();
        char c = s.charAt(i);
        if (c == '{') {
            i++; Map<String, Object> m = new LinkedHashMap<>();
            if (eat('}')) return m;
            do { space(); if (i >= s.length() || s.charAt(i) != '"') throw bad(); String k = text(); if (!eat(':')) throw bad(); m.put(k, value(depth + 1)); } while (eat(','));
            if (!eat('}')) throw bad();
            return m;
        }
        if (c == '[') {
            i++; List<Object> l = new ArrayList<>();
            if (eat(']')) return l;
            do l.add(value(depth + 1)); while (eat(','));
            if (!eat(']')) throw bad();
            return l;
        }
        if (c == '"') return text();
        for (Object[] w : new Object[][] {{"true", true}, {"false", false}, {"null", null}}) if (s.startsWith((String) w[0], i)) { i += ((String) w[0]).length(); return w[1]; }
        int a = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        try { return Double.valueOf(s.substring(a, i)); } catch (NumberFormatException e) { throw bad(); }
    }

    private String text() {
        StringBuilder b = new StringBuilder(); i++;
        while (true) {
            if (i >= s.length()) throw bad();
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c != '\\') { b.append(c); continue; }
            if (i >= s.length()) throw bad();
            c = s.charAt(i++);
            switch (c) {
                case 'n': b.append('\n'); break; case 't': b.append('\t'); break; case 'r': b.append('\r'); break; case 'b': b.append('\b'); break; case 'f': b.append('\f'); break;
                case 'u': if (i + 4 > s.length()) throw bad(); try { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); } catch (NumberFormatException e) { throw bad(); } i += 4; break;
                default: b.append(c);
            }
        }
    }
}
