package util;

/**
 *
 * @author markjimuel
 */

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A tiny JSON reader and writer (no outside library needed).
 * Parsed values are: Map, List, String, Long, Double, Boolean or null.
 */
public final class Json {
    private Json() {}

    public static final class JsonException extends Exception {
        public JsonException(String message) { super(message); }
    }

    // ---------- writing ----------

    /** Quotes and escapes a string for JSON. */
    public static String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }

    // ---------- reading ----------

    public static Object parse(String text) throws JsonException {
        if (text.startsWith("\uFEFF")) text = text.substring(1);        // byte-order mark
        Parser p = new Parser(text);
        p.skip();
        Object v = p.value(0);
        p.skip();
        if (p.i < text.length()) throw p.error("Unexpected text after the end of the data");
        return v;
    }

    private static final class Parser {
        final String s;
        int i = 0;
        Parser(String s) { this.s = s; }

        JsonException error(String msg) { return new JsonException(msg + " (at character " + i + ")"); }

        void skip() {
            while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == '\n' || s.charAt(i) == '\r' || s.charAt(i) == '\t')) i++;
        }

        Object value(int depth) throws JsonException {
            if (depth > 64) throw error("Data is nested too deeply");
            if (i >= s.length()) throw error("Unexpected end of data");
            char c = s.charAt(i);
            if (c == '{') return object(depth);
            if (c == '[') return array(depth);
            if (c == '"') return string();
            if (s.startsWith("true", i))  { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i))  { i += 4; return null; }
            if (c == '-' || (c >= '0' && c <= '9')) return number();
            throw error("Unexpected character '" + c + "'");
        }

        Map<String, Object> object(int depth) throws JsonException {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;                                   // {
            skip();
            if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
            while (true) {
                skip();
                if (i >= s.length() || s.charAt(i) != '"') throw error("Expected a name in quotes");
                String key = string();
                skip();
                if (i >= s.length() || s.charAt(i) != ':') throw error("Expected ':'");
                i++;
                skip();
                m.put(key, value(depth + 1));
                skip();
                if (i >= s.length()) throw error("Unexpected end of data");
                char c = s.charAt(i++);
                if (c == '}') return m;
                if (c != ',') throw error("Expected ',' or '}'");
            }
        }

        List<Object> array(int depth) throws JsonException {
            List<Object> l = new ArrayList<>();
            i++;                                   // [
            skip();
            if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
            while (true) {
                skip();
                l.add(value(depth + 1));
                skip();
                if (i >= s.length()) throw error("Unexpected end of data");
                char c = s.charAt(i++);
                if (c == ']') return l;
                if (c != ',') throw error("Expected ',' or ']'");
            }
        }

        String string() throws JsonException {
            StringBuilder sb = new StringBuilder();
            i++;                                   // opening quote
            while (true) {
                if (i >= s.length()) throw error("Text is missing its closing quote");
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c != '\\') { sb.append(c); continue; }
                if (i >= s.length()) throw error("Unexpected end of data");
                char e = s.charAt(i++);
                switch (e) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (i + 4 > s.length()) throw error("Bad \\u escape");
                        try { sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); }
                        catch (NumberFormatException ex) { throw error("Bad \\u escape"); }
                        i += 4;
                    }
                    default -> throw error("Bad escape '\\" + e + "'");
                }
            }
        }

        Object number() throws JsonException {
            int start = i;
            if (s.charAt(i) == '-') i++;
            while (i < s.length() && "0123456789.eE+-".indexOf(s.charAt(i)) >= 0) i++;
            String t = s.substring(start, i);
            try {
                if (t.indexOf('.') < 0 && t.indexOf('e') < 0 && t.indexOf('E') < 0) return Long.parseLong(t);
                return Double.parseDouble(t);
            } catch (NumberFormatException ex) {
                i = start;
                throw error("Bad number '" + t + "'");
            }
        }
    }
}
