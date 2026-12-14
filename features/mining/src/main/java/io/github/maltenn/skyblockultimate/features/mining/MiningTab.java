package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small helpers for the mining tab-list widgets and numbers. */
final class MiningTab {
    /** Hypixel Mod API mode ids of the mining islands. */
    static final String DWARVEN_MINES = "mining_3";
    static final String CRYSTAL_HOLLOWS = "crystal_hollows";
    static final String MINESHAFT = "mineshaft";

    private static final Pattern NUMBER = Pattern.compile("([\\d.,]+)\\s*([kKmMbB]?)");
    private static final Pattern DURATION = Pattern.compile(
            "(?:(\\d+)d)?\\s*(?:(\\d+)h)?\\s*(?:(\\d+)m)?\\s*(?:(\\d+)s)?");

    private MiningTab() {
    }

    /** Calls {@code reader} with the widget now and whenever it changes (empty when it is gone). */
    static void watch(FeatureContext context, String name, Consumer<Optional<TabWidget>> reader) {
        reader.accept(context.service(SkyblockState.class).tabList().widget(name));
        context.on(TabWidgetChanged.class, e -> {
            if (e.name().equalsIgnoreCase(name)) {
                reader.accept(e.widget());
            }
        });
    }

    /** {@code 1,234,567}, {@code 2.5k}, {@code 1.2M} as a number; empty when the text has none. */
    static OptionalLong number(String text) {
        Matcher m = NUMBER.matcher(text);
        if (!m.find()) {
            return OptionalLong.empty();
        }
        try {
            double value = Double.parseDouble(m.group(1).replace(",", ""));
            double factor = switch (m.group(2).toLowerCase(Locale.ROOT)) {
                case "k" -> 1e3;
                case "m" -> 1e6;
                case "b" -> 1e9;
                default -> 1;
            };
            return OptionalLong.of(Math.round(value * factor));
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }

    /** {@code 1d 2h}, {@code 2h 5m}, {@code 45s}, {@code 30m 2s} as seconds; empty when not a duration. */
    static OptionalLong seconds(String text) {
        Matcher m = DURATION.matcher(text.strip());
        if (!m.matches() || (m.group(1) == null && m.group(2) == null && m.group(3) == null && m.group(4) == null)) {
            return OptionalLong.empty();
        }
        long total = 0;
        long[] unit = {86_400, 3_600, 60, 1};
        for (int i = 0; i < 4; i++) {
            if (m.group(i + 1) != null) {
                total += Long.parseLong(m.group(i + 1)) * unit[i];
            }
        }
        return OptionalLong.of(total);
    }

    /** Seconds as {@code 2h 5m}, {@code 4m 12s} or {@code 38s}. */
    static String duration(long seconds) {
        long s = Math.max(0, seconds);
        if (s >= 3_600) {
            return s / 3_600 + "h " + s % 3_600 / 60 + "m";
        }
        if (s >= 60) {
            return s / 60 + "m " + s % 60 + "s";
        }
        return s + "s";
    }

    /** {@code 1.2M}, {@code 38k}, {@code 512}. */
    static String compact(long n) {
        long a = Math.abs(n);
        if (a >= 1_000_000) {
            return String.format(Locale.ROOT, "%.1fM", n / 1e6).replace(".0M", "M");
        }
        if (a >= 10_000) {
            return Math.round(n / 1e3) + "k";
        }
        if (a >= 1_000) {
            return String.format(Locale.ROOT, "%.1fk", n / 1e3).replace(".0k", "k");
        }
        return Long.toString(n);
    }

    /** {@code MITHRIL GOURMAND} as {@code Mithril Gourmand}, {@code 2X POWDER} as {@code 2x Powder}. */
    static String titleCase(String upper) {
        StringBuilder out = new StringBuilder();
        for (String word : upper.strip().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.isDigit(word.charAt(0)) ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return out.toString();
    }
}
