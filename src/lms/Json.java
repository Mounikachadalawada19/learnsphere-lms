package lms;

import java.util.*;

/** Minimal JSON parser and writer, so the project needs no external libraries. */
public final class Json {
    private final String s;
    private int i;
    private int depth;

    private Json(String s) { this.s = s; }

    public static Object parse(String text) {
        Json p = new Json(text);
        Object v = p.value();
        p.ws();
        if (p.i != p.s.length()) throw new IllegalArgumentException("Unexpected data after JSON");
        return v;
    }

    private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

    private char peek() {
        ws();
        if (i >= s.length()) throw new IllegalArgumentException("Unexpected end of JSON");
        return s.charAt(i);
    }

    private boolean eat(char c) {
        if (peek() == c) { i++; return true; }
        return false;
    }

    private void expect(char c) {
        if (!eat(c)) throw new IllegalArgumentException("Expected '" + c + "' at position " + i);
    }

    private Object value() {
        char c = peek();
        if (++depth > 20) throw new IllegalArgumentException("JSON nested too deeply");
        Object result;
        if (c == '{') {
            i++;
            Map<String, Object> m = new LinkedHashMap<>();
            if (!eat('}')) {
                do {
                    String key = string();
                    expect(':');
                    m.put(key, value());
                } while (eat(','));
                expect('}');
            }
            result = m;
        } else if (c == '[') {
            i++;
            List<Object> l = new ArrayList<>();
            if (!eat(']')) {
                do { l.add(value()); } while (eat(','));
                expect(']');
            }
            result = l;
        } else if (c == '"') {
            result = string();
        } else if (s.startsWith("true", i)) { i += 4; result = true; }
        else if (s.startsWith("false", i)) { i += 5; result = false; }
        else if (s.startsWith("null", i)) { i += 4; result = null; }
        else {
            int start = i;
            while (i < s.length() && "+-.eE0123456789".indexOf(s.charAt(i)) >= 0) i++;
            result = Double.valueOf(s.substring(start, i));
        }
        depth--;
        return result;
    }

    private String string() {
        expect('"');
        StringBuilder b = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c != '\\') { b.append(c); continue; }
            if (i >= s.length()) break;
            char e = s.charAt(i++);
            switch (e) {
                case 'n' -> b.append('\n');
                case 't' -> b.append('\t');
                case 'r' -> b.append('\r');
                case 'b' -> b.append('\b');
                case 'f' -> b.append('\f');
                case 'u' -> {
                    if (i + 4 > s.length()) throw new IllegalArgumentException("Bad unicode escape");
                    b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                }
                default -> b.append(e);
            }
        }
        throw new IllegalArgumentException("Unterminated string");
    }

    public static String write(Object o) {
        StringBuilder b = new StringBuilder();
        write(o, b);
        return b.toString();
    }

    private static void write(Object o, StringBuilder b) {
        if (o == null) b.append("null");
        else if (o instanceof Number || o instanceof Boolean) b.append(o);
        else if (o instanceof Map<?, ?> m) {
            b.append('{');
            boolean first = true;
            for (var e : m.entrySet()) {
                if (!first) b.append(',');
                first = false;
                write(String.valueOf(e.getKey()), b);
                b.append(':');
                write(e.getValue(), b);
            }
            b.append('}');
        } else if (o instanceof Collection<?> c) {
            b.append('[');
            boolean first = true;
            for (Object x : c) {
                if (!first) b.append(',');
                first = false;
                write(x, b);
            }
            b.append(']');
        } else {
            b.append('"');
            for (char c : o.toString().toCharArray()) {
                if (c == '"' || c == '\\') b.append('\\').append(c);
                else if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                else b.append(c);
            }
            b.append('"');
        }
    }

    /** Convenience builder: obj("id", 1, "name", "x") */
    public static Map<String, Object> obj(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int k = 0; k < kv.length; k += 2) m.put((String) kv[k], kv[k + 1]);
        return m;
    }
}
