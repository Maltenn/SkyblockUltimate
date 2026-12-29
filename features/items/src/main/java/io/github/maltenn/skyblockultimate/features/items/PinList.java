package io.github.maltenn.skyblockultimate.features.items;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Pattern;

record PinList(List<Pin> pins, int errors) {
    record Pin(String query, OptionalLong goal, OptionalLong low) {}

    static final int MOST = 12;
    // A comma between digits starts a thousands group only when exactly three digits follow.
    private static final Pattern SEPARATOR = Pattern.compile(";|(?<!\\d),|,(?!\\d{3}(?!\\d))");
    private static final Pattern AMOUNT = Pattern.compile("(\\d+(?:,\\d{3})*+(?:\\.\\d+)?)([kKmMbB]?)");

    static PinList parse(String text) {
        return parse(text, MOST);
    }

    /** @param most how many entries count, the rest is left out */
    static PinList parse(String text, int most) {
        var pins = new ArrayList<Pin>();
        var seen = new HashSet<String>();
        int errors = 0;
        for (String part : SEPARATOR.split(text == null ? "" : text)) {
            if (part.isBlank()) continue;
            String[] fields = part.strip().split("(?=[:<])");
            String query = fields[0].strip();
            if (query.startsWith(":") || query.startsWith("<")) {
                errors++;
                continue;
            }
            if (!seen.add(query.toLowerCase(Locale.ROOT))) continue;
            OptionalLong goal = OptionalLong.empty(), low = OptionalLong.empty();
            boolean bad = false;
            for (int i = 1; i < fields.length; i++) {
                var value = amount(fields[i].substring(1).strip());
                if (value.isEmpty()) bad = true;
                else if (fields[i].startsWith(":")) goal = value;
                else low = value;
            }
            if (bad) errors++;
            pins.add(new Pin(query, goal, low));
            if (pins.size() == most) break;
        }
        return new PinList(List.copyOf(pins), errors);
    }

    /** The list with one item more or less. @param pinned whether it is on the list now */
    record Toggled(String text, boolean pinned) {}

    /** Takes a pin off by any of its spellings, goals included, or puts the item last. Empty when 12 are taken. */
    static Optional<Toggled> toggle(String text, String id, String name) {
        return toggle(text, id, name, MOST);
    }

    static Optional<Toggled> toggle(String text, String id, String name, int most) {
        var kept = new ArrayList<String>();
        boolean found = false;
        for (String part : SEPARATOR.split(text == null ? "" : text)) {
            if (part.isBlank()) continue;
            String query = part.strip().split("(?=[:<])")[0].strip();
            if (query.equalsIgnoreCase(name) || !id.isEmpty() && query.equalsIgnoreCase(id)) found = true;
            else kept.add(part.strip());
        }
        if (found) return Optional.of(new Toggled(String.join("; ", kept), false));
        // INK_SACK:4 would read as a goal of four, so such an item goes by its name.
        String query = id.isEmpty() || id.matches(".*[;,:<].*") ? name : id;
        if (query.isBlank() || query.matches(".*[;,:<].*") || parse(text, most).pins().size() >= most) return Optional.empty();
        kept.add(query);
        return Optional.of(new Toggled(String.join("; ", kept), true));
    }

    private static OptionalLong amount(String input) {
        var match = AMOUNT.matcher(input);
        if (!match.matches()) return OptionalLong.empty();
        int scale = switch (match.group(2).toLowerCase(Locale.ROOT)) {
            case "k" -> 3;
            case "m" -> 6;
            case "b" -> 9;
            default -> 0;
        };
        if (scale == 0 && input.contains(".")) return OptionalLong.empty();
        try {
            long n = new BigDecimal(match.group(1).replace(",", "")).movePointRight(scale).longValueExact();
            return n > 0 ? OptionalLong.of(n) : OptionalLong.empty();
        } catch (ArithmeticException | NumberFormatException invalid) {
            return OptionalLong.empty();
        }
    }
}
