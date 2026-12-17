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

/** Small helpers for the Garden's tab-list widgets. */
final class GardenTab {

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
        Matcher m = GardenPatterns.NUMBER.compiled().matcher(text);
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
        Matcher m = GardenPatterns.NAME.compiled().matcher(line);
        return m.matches() ? m.group("name").strip() : "";
    }

    /** {@code 9m}, {@code 1h 5m}, {@code 30s} as seconds; empty when not a duration. */
    static OptionalLong seconds(String text) {
        Matcher m = GardenPatterns.TIME.compiled().matcher(text.strip());
        if (!m.matches()) return OptionalLong.empty();
        // Days, hours, minutes, seconds.
        long seconds = 0;
        for (int i = 1; i <= 4; i++) {
            seconds *= i == 2 ? 24 : 60;
            if (m.group(i) != null) seconds += Long.parseLong(m.group(i));
        }
        return OptionalLong.of(seconds);
    }
}
