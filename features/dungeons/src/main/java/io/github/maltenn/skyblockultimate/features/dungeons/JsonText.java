package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

/**
 * Reads JSON somebody else wrote: maps, lists, strings, doubles, booleans and null. Bounded in depth and number of values,
 * and anything broken is an {@link IllegalArgumentException}.
 */
final class JsonText {
    private static final int DEPTH = 16, VALUES = 200_000;
    private final String text;
    private int at, values;

    private JsonText(String text) { this.text = text; }

    static Object read(String text) {
        var reader = new JsonText(text);
        Object value = reader.value(0);
        reader.space();
        if (reader.at != text.length()) throw reader.broken();
        return value;
    }

    private IllegalArgumentException broken() { return new IllegalArgumentException("Damaged JSON at " + at); }

    private void space() {
        while (at < text.length() && " \t\r\n".indexOf(text.charAt(at)) >= 0) at++;
    }

    private char next() {
        if (at >= text.length()) throw broken();
        return text.charAt(at++);
    }

    /** True, and past it, when the next character is this one. */
    private boolean take(char c) {
        space();
        if (at >= text.length() || text.charAt(at) != c) return false;
        at++;
        return true;
    }

    private void need(char c) { if (!take(c)) throw broken(); }

    private Object value(int depth) {
        if (depth > DEPTH || ++values > VALUES) throw broken();
        if (take('{')) {
            var map = new LinkedHashMap<String, Object>();
            if (take('}')) return map;
            do {
                need('"');
                String key = string();
                need(':');
                map.put(key, value(depth + 1));
            } while (take(','));
            need('}');
            return map;
        }
        if (take('[')) {
            var list = new ArrayList<Object>();
            if (take(']')) return list;
            do {
                list.add(value(depth + 1));
            } while (take(','));
            need(']');
            return list;
        }
        if (take('"')) return string();
        int from = at;
        while (at < text.length() && ",]} \t\r\n".indexOf(text.charAt(at)) < 0) at++;
        String word = text.substring(from, at);
        return switch (word) {
            case "true" -> true;
            case "false" -> false;
            case "null" -> null;
            default -> {
                if (word.length() > 40 || !word.matches("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?")) throw broken();
                yield Double.valueOf(word);
            }
        };
    }

    private String string() {
        var out = new StringBuilder();
        for (char c = next(); c != '"'; c = next()) {
            if (c != '\\') {
                out.append(c);
                continue;
            }
            c = next();
            switch (c) {
                case '"', '\\', '/' -> out.append(c);
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'u' -> {
                    if (at + 4 > text.length() || !text.substring(at, at + 4).matches("[0-9a-fA-F]{4}")) throw broken();
                    out.append((char) Integer.parseInt(text.substring(at, at + 4), 16));
                    at += 4;
                }
                default -> throw broken();
            }
        }
        return out.toString();
    }
}
