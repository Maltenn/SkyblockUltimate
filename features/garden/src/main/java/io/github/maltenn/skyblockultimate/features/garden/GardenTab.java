package io.github.maltenn.skyblockultimate.features.garden;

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

/** Small helpers for the Garden's tab-list widgets. */
final class GardenTab {
    private static final Pattern NUMBER = Pattern.compile("([\\d.,]+)\\s*([kKmMbB]?)");

    private GardenTab() {
    }

    /** Calls {@code reader} with the widget now and whenever it changes (empty when it is gone). */
    static void watch(FeatureContext context, String name, Consumer<Optional<TabWidget>> reader) {
        reader.accept(context.service(SkyblockState.class).tabList().widget(name));
        context.on(TabWidgetChanged.class, e -> {
            if (e.name().equals(name)) {
                reader.accept(e.widget());
            }
        });
    }

    /** {@code 2k} as 2,000, {@code 1.5M}, {@code 60}; empty when the text has no number. */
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

    /** Drops Hypixel's private-use icon glyphs and other symbols in front of a name. */
    static String name(String line) {
        return line.replaceAll("^[^\\p{L}]+", "").strip();
    }

    /** {@code 9m}, {@code 1h 5m}, {@code 30s} as seconds; empty when not a duration. */
    static OptionalLong seconds(String text) {
        Matcher m = Pattern.compile("(?:(\\d+)h)?\\s*(?:(\\d+)m)?\\s*(?:(\\d+)s)?").matcher(text.strip());
        if (!m.matches() || (m.group(1) == null && m.group(2) == null && m.group(3) == null)) {
            return OptionalLong.empty();
        }
        long h = m.group(1) == null ? 0 : Long.parseLong(m.group(1));
        long min = m.group(2) == null ? 0 : Long.parseLong(m.group(2));
        long s = m.group(3) == null ? 0 : Long.parseLong(m.group(3));
        return OptionalLong.of(h * 3600 + min * 60 + s);
    }
}
