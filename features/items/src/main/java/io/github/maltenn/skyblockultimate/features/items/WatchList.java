package io.github.maltenn.skyblockultimate.features.items;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Pattern;

/** Grammar for the player's setting only. */
record WatchList(List<Watch> entries, int errors) {
    record Watch(String query, boolean wildcard, OptionalLong every, OptionalLong total,
                 OptionalLong floorPerHour, boolean quiet) {}

    private static final Pattern SEPARATOR = Pattern.compile(";|(?<!\\d),|,(?!\\d{3}(?!\\d))");
    private static final Pattern MODIFIER = Pattern.compile("(?i)(?=[+=<]|\\bquiet\\b)");
    private static final Pattern AMOUNT = Pattern.compile("(\\d+(?:,\\d{3})*+(?:\\.\\d+)?)([kmb]?)");

    static WatchList parse(String text) {
        var entries = new ArrayList<Watch>();
        var seen = new HashSet<String>();
        int errors = 0;
        for (String part : SEPARATOR.split(text == null ? "" : text)) {
            if (part.isBlank()) continue;
            String[] fields = MODIFIER.split(part.strip());
            String query = fields[0].strip();
            if (MODIFIER.matcher(query).lookingAt()) {
                errors++;
                continue;
            }
            if (!seen.add(query.toLowerCase(Locale.ROOT))) continue;
            OptionalLong every = OptionalLong.empty(), total = OptionalLong.empty(), floor = OptionalLong.empty();
            boolean quiet = false;
            for (int i = 1; i < fields.length; i++) {
                String field = fields[i].strip().toLowerCase(Locale.ROOT);
                if (field.equals("quiet")) {
                    quiet = true;
                    continue;
                }
                boolean rate = field.startsWith("<");
                if (rate && !field.endsWith("/h")) {
                    errors++;
                    continue;
                }
                var n = amount(field.substring(1, field.length() - (rate ? 2 : 0)).strip());
                if (n.isEmpty()) errors++;
                else if (rate) floor = n;
                else if (field.startsWith("+")) every = n;
                else total = n;
            }
            entries.add(new Watch(query, query.contains("*"), every, total, floor, quiet));
            if (entries.size() == 16) break;
        }
        return new WatchList(List.copyOf(entries), errors);
    }

    private static OptionalLong amount(String s) {
        var m = AMOUNT.matcher(s);
        if (!m.matches()) return OptionalLong.empty();
        int scale = switch (m.group(2)) {
            case "k" -> 3;
            case "m" -> 6;
            case "b" -> 9;
            default -> 0;
        };
        if (scale == 0 && s.contains(".")) return OptionalLong.empty();
        try {
            long n = new BigDecimal(m.group(1).replace(",", "")).movePointRight(scale).longValueExact();
            if (n > 0) return OptionalLong.of(n);
        } catch (ArithmeticException | NumberFormatException ignored) {
            // Fractional or outside the range of a count.
        }
        return OptionalLong.empty();
    }

    static boolean matches(Watch watch, String id, String name) {
        String query = watch.query();
        if (!watch.wildcard()) return query.equalsIgnoreCase(id) || query.equalsIgnoreCase(name);
        int i = 0, j = 0, star = -1, retry = 0;
        while (j < name.length()) {
            if (i < query.length() && query.charAt(i) == '*') {
                star = i++;
                retry = j;
            } else if (query.regionMatches(true, i, name, j, 1)) {
                i++;
                j++;
            } else if (star >= 0) {
                i = star + 1;
                j = ++retry;
            } else return false;
        }
        while (i < query.length() && query.charAt(i) == '*') i++;
        return i == query.length();
    }

    Watch resolve(String id, String name) {
        Watch exact = null, wildcard = null;
        for (var watch : entries) {
            if (!matches(watch, id, name)) continue;
            if (watch.query().equalsIgnoreCase(id)) return watch;
            if (!watch.wildcard()) exact = watch;
            else if (wildcard == null) wildcard = watch;
        }
        return exact != null ? exact : wildcard;
    }
}
