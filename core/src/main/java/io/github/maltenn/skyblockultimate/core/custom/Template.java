package io.github.maltenn.skyblockultimate.core.custom;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Text with values in braces, for custom HUD widgets and rule actions: {@code Purse:
 * {skyblock.purse:short}}. A placeholder is a value name and an optional format:
 *
 * <ul>
 *   <li>{@code short}: 1.2k, 3.4M, 5.6B</li>
 *   <li>{@code comma}: 1,234,567</li>
 *   <li>{@code int}: rounded, no separators</li>
 *   <li>{@code 1dp}, {@code 2dp}: one or two decimals</li>
 *   <li>{@code time}: a number of seconds as a countdown (12m 40s)</li>
 *   <li>{@code percent}: 0.42 as 42%</li>
 *   <li>{@code yesno}: true as Yes, false as No</li>
 *   <li>{@code upper}, {@code lower}: text case</li>
 * </ul>
 *
 * <p>A value that is missing shows as {@code -}. Write {@code {{} for a literal brace.
 */
public final class Template {
    public static final int MAX_LENGTH = 500;
    public static final String MISSING = "-";

    private sealed interface Part permits Literal, Placeholder {
    }

    private record Literal(String text) implements Part {
    }

    private record Placeholder(String name, String format) implements Part {
    }

    private static final List<String> FORMATS = List.of("short", "comma", "int", "1dp", "2dp", "time", "percent",
            "yesno", "upper", "lower");

    private final String source;
    private final List<Part> parts;

    private Template(String source, List<Part> parts) {
        this.source = source;
        this.parts = parts;
    }

    /**
     * Parses a template.
     *
     * @throws IllegalArgumentException with a message a player can act on, if it is not valid
     */
    public static Template parse(String source) {
        Objects.requireNonNull(source);
        if (source.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("text is longer than " + MAX_LENGTH + " characters");
        }
        List<Part> parts = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (c == '{' && source.startsWith("{{}", i)) {
                literal.append('{');
                i += 3;
            } else if (c == '{') {
                int end = source.indexOf('}', i);
                if (end < 0) {
                    throw new IllegalArgumentException("a '{' has no matching '}'");
                }
                String inside = source.substring(i + 1, end).strip();
                int colon = inside.indexOf(':');
                String name = colon < 0 ? inside : inside.substring(0, colon).strip();
                String format = colon < 0 ? "" : inside.substring(colon + 1).strip().toLowerCase(Locale.ROOT);
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("'{}' needs a value name inside");
                }
                if (!format.isEmpty() && !FORMATS.contains(format)) {
                    throw new IllegalArgumentException("unknown format '" + format + "'; use one of " + FORMATS);
                }
                if (!literal.isEmpty()) {
                    parts.add(new Literal(literal.toString()));
                    literal.setLength(0);
                }
                parts.add(new Placeholder(name, format));
                i = end + 1;
            } else {
                literal.append(c);
                i++;
            }
        }
        if (!literal.isEmpty()) {
            parts.add(new Literal(literal.toString()));
        }
        return new Template(source, List.copyOf(parts));
    }

    /** The value names this template reads. */
    public List<String> names() {
        return parts.stream().filter(p -> p instanceof Placeholder).map(p -> ((Placeholder) p).name()).toList();
    }

    /** Fills the template; {@code lookup} gives a value by name, or null when missing. */
    public String render(Function<String, Object> lookup) {
        StringBuilder out = new StringBuilder();
        for (Part part : parts) {
            switch (part) {
                case Literal literal -> out.append(literal.text());
                case Placeholder p -> out.append(format(lookup.apply(p.name()), p.format()));
            }
        }
        return out.toString();
    }

    public String source() {
        return source;
    }

    @Override
    public String toString() {
        return source;
    }

    /** One value in one of the formats above; empty format means its natural text. */
    public static String format(Object value, String format) {
        if (value == null) {
            return MISSING;
        }
        Double number = Expression.number(value);
        return switch (format) {
            case "short" -> number == null ? value.toString() : shortNumber(number);
            case "comma" -> number == null ? value.toString() : decimals(number, "#,##0");
            case "int" -> number == null ? value.toString() : Long.toString(Math.round(number));
            case "1dp" -> number == null ? value.toString() : decimals(number, "#,##0.0");
            case "2dp" -> number == null ? value.toString() : decimals(number, "#,##0.00");
            case "time" -> number == null ? value.toString()
                    : SkyblockCalendar.countdown(Duration.ofSeconds(Math.round(number)));
            case "percent" -> number == null ? value.toString() : decimals(number * 100, "0.#") + "%";
            case "yesno" -> value instanceof Boolean on ? on ? "Yes" : "No" : value.toString();
            case "upper" -> value.toString().toUpperCase(Locale.ROOT);
            case "lower" -> value.toString().toLowerCase(Locale.ROOT);
            default -> natural(value);
        };
    }

    private static String natural(Object value) {
        if (value instanceof io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate date) {
            return date.season().displayName() + " " + SkyblockCalendar.ordinal(date.day());
        }
        if (value instanceof Double d) {
            return d == Math.rint(d) && Math.abs(d) < 1e15 ? Long.toString(d.longValue()) : decimals(d, "#,##0.##");
        }
        if (value instanceof Float f) {
            return natural(f.doubleValue());
        }
        return value.toString();
    }

    /** 999, 1.2k, 12.3k, 1.2M, 4.5B; negative numbers keep their sign. */
    public static String shortNumber(double value) {
        double abs = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (abs < 1_000) {
            return sign + decimals(abs, "0.#");
        }
        String[] units = {"k", "M", "B", "T"};
        double scaled = abs;
        int unit = -1;
        while (scaled >= 1_000 && unit < units.length - 1) {
            scaled /= 1_000;
            unit++;
        }
        // 999.95k rounds to 1000.0k: move to the next unit instead.
        if (scaled >= 999.95 && unit < units.length - 1) {
            scaled /= 1_000;
            unit++;
        }
        return sign + decimals(scaled, "0.#") + units[unit];
    }

    private static String decimals(double value, String pattern) {
        DecimalFormat format = new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.ROOT));
        return format.format(value);
    }
}
