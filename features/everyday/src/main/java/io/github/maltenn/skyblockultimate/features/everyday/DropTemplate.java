package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;

final class DropTemplate {
    // Player-authored placeholders only.
    private static final Pattern SLOT = Pattern.compile("\\{([a-z_]+)(?::([a-z]+))?}");
    private static final Set<String> KNOWN = Set.of("kind", "item", "magic_find", "rarity", "count", "bonus",
            "item_id", "price", "value", "total", "ls_total", "session", "lootshare", "first", "since_seconds",
            "drops_since", "best_magic_find", "average_magic_find", "line", "count_text", "mf_text", "ls_text",
            "value_text", "gap_text", "name", "pet_rarity", "doubled", "doubled_text", "named_by_item");

    static String fill(String template, Map<String, Object> fields) {
        String text = SLOT.matcher(template).replaceAll(m -> {
            Object value = fields.get(m.group(1));
            String rendered = value != null ? format(value, m.group(2))
                    : KNOWN.contains(m.group(1)) ? "" : m.group();
            return Matcher.quoteReplacement(rendered);
        }).replaceAll("[§\\p{Cc}\\p{Zl}\\p{Zp}]", "");
        return text.length() <= 256 ? text : text.substring(0, Character.isHighSurrogate(text.charAt(255)) ? 255 : 256);
    }

    static String time(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    private static String format(Object value, String style) {
        if ("upper".equals(style)) return value.toString().toUpperCase(Locale.ROOT);
        if ("lower".equals(style)) return value.toString().toLowerCase(Locale.ROOT);
        if (!(value instanceof Number number) || style == null) return value.toString();
        double n = number.doubleValue();
        return switch (style) {
            case "short" -> Format.shortNumber(n);
            case "comma" -> new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(n);
            case "int" -> Long.toString(Math.round(n));
            case "time" -> time(Math.round(n));
            case "percent" -> new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(n * 100) + "%";
            default -> value.toString();
        };
    }
}
