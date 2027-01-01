package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.stream.Stream;

/** Small helpers for the mining tab-list widgets and numbers. */
final class MiningTab {
    /** Hypixel Mod API mode ids of the mining islands. */
    static final String DWARVEN_MINES = "mining_3";
    static final String CRYSTAL_HOLLOWS = "crystal_hollows";
    static final String MINESHAFT = "mineshaft";

    private MiningTab() {
    }

    static boolean kingsScent(TabList tab) {
        return Stream.concat(tab.footer().stream(), tab.widgets().stream()
                .flatMap(w -> Stream.concat(Stream.of(w.header()), w.lines().stream())))
                .anyMatch(line -> MiningPatterns.SCENT.compiled().matcher(line).matches());
    }

    /** Calls {@code reader} with the widget now and whenever it changes (empty when it is gone). */
    static void watch(FeatureContext context, String name, Consumer<Optional<TabWidget>> reader) {
        reader.accept(context.service(SkyblockState.class).tabList().widget(name));
        onChange(context, name, reader);
    }

    static void onChange(FeatureContext context, String name, Consumer<Optional<TabWidget>> reader) {
        context.on(TabWidgetChanged.class, e -> {
            if (e.name().equalsIgnoreCase(name)) {
                reader.accept(e.widget());
            }
        });
    }

    /** {@code 1,234,567}, {@code 2.5k}, {@code 1.2M} as a number; empty when the text has none. */
    static OptionalLong number(String text) {
        var pattern = MiningPatterns.NUMBER.compiled();
        if (pattern.pattern().equals(MiningPatterns.NUMBER.regex())) {
            long plain = plain(text);
            if (plain >= 0) return OptionalLong.of(plain);
        }
        Matcher m = pattern.matcher(text);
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

    /**
     * What the game sends nearly always, read without the expression: digits and commas, or up to six digits
     * with a point and a unit such as {@code 12.5k}. -1 for everything else.
     */
    private static long plain(String text) {
        long value = 0, unit = 1;
        int digits = 0, decimals = -1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                if (++digits > 15) return -1;
                value = value * 10 + c - '0';
                if (decimals >= 0) decimals++;
            } else if (c == '.' && decimals < 0) {
                decimals = 0;
            } else if (c != ',') {
                unit = switch (c) {
                    case 'k', 'K' -> 1_000;
                    case 'm', 'M' -> 1_000_000;
                    case 'b', 'B' -> 1_000_000_000;
                    default -> 0;
                };
                if (unit == 0 || i != text.length() - 1) return -1;
            }
        }
        if (digits == 0) return -1;
        if (decimals <= 0 && unit == 1) return value;
        // Whole results only: rounding stays with the expression's reading.
        if (digits > 6) return -1;
        value *= unit;
        for (int i = 0; i < decimals; i++) {
            if (value % 10 != 0) return -1;
            value /= 10;
        }
        return value;
    }

    /** {@code 1d 2h}, {@code 2h 5m}, {@code 45s}, {@code 30m 2s} as seconds; empty when not a duration. */
    static OptionalLong seconds(String text) {
        Matcher m = MiningPatterns.DURATION.compiled().matcher(text.strip());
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

    /** Seconds as {@code 2h 5m}, {@code 4m 12s} or {@code 38s}: the shared form. */
    static String duration(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }

    /** {@code 1.2M}, {@code 38k}, {@code 512}. */
    static String compact(long n) {
        long a = Math.abs(n);
        // What rounds up to 1000k is 1M.
        if (a >= 999_950_000) return tenths(n, (a + 50_000_000) / 100_000_000, "B");
        if (a >= 999_500) {
            return tenths(n, (a + 50_000) / 100_000, "M");
        }
        if (a >= 10_000) {
            return (n < 0 ? "−" : "") + Math.abs(Math.round(n / 1e3)) + "k";
        }
        if (a >= 1_000) {
            return tenths(n, (a + 50) / 100, "k");
        }
        return (n < 0 ? "−" : "") + a;
    }

    private static String tenths(long n, long tenths, String unit) {
        return (n < 0 ? "−" : "") + tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + unit;
    }

    /** The best loot, published as {@code Frozen Scute 1.1M · Glacite Jewel 95k}: one row for each item. */
    static void topRows(String text, List<Element> rows) {
        if (text.isBlank()) return;
        for (String item : text.split(" · ")) {
            int amount = item.lastIndexOf(' ');
            rows.add(amount < 0 ? Ui.hint(item) : Ui.row(item.substring(0, amount), item.substring(amount + 1)));
        }
    }

    /** {@code 1,234,567}, a loss with the real minus sign. */
    static String grouped(long n) {
        String digits = Long.toString(n).replace('-', '−');
        int sign = n < 0 ? 1 : 0;
        if (digits.length() - sign <= 3) return digits;
        var out = new StringBuilder(digits.length() + 6);
        for (int i = 0; i < digits.length(); i++) {
            if (i > sign && (digits.length() - i) % 3 == 0) out.append(',');
            out.append(digits.charAt(i));
        }
        return out.toString();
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
