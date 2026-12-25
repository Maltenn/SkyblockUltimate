package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class WeatherHint {
    private record Destination(String name, String warp) {}

    // docs/game/islands-events-mayors.md §6. The Fast Travel menu names moonglade, not galatea.
    // Recordings decide which actually have weather.
    private static final Map<String, Destination> DESTINATIONS = Map.of(
            "spiders_den", new Destination("Spider's Den", "spider"),
            "the_park", new Destination("The Park", "park"),
            "galatea", new Destination("Galatea", "moonglade"),
            "backwater_bayou", new Destination("Backwater Bayou", "bayou"),
            "jerrys_workshop", new Destination("Jerry's Workshop", "jerry"));

    private WeatherHint() {}

    static String name(String island) {
        Destination destination = DESTINATIONS.get(island);
        return destination == null ? WeatherPatterns.display(island) : destination.name;
    }

    static Optional<TextInputs.Hint> hint(String text, String here, Set<String> wanted,
                                          WeatherBook book, long now, long minutes) {
        String input = text.toLowerCase(Locale.ROOT);
        if (!input.equals("/warp") && !input.startsWith("/warp ")) return Optional.empty();
        long best = Long.MAX_VALUE;
        TextInputs.Hint result = null;
        for (String island : book.islands()) {
            Destination destination = DESTINATIONS.get(island);
            if (destination == null || island.equals(here)) continue;
            String command = "/warp " + destination.warp;
            // Release Enter after the field has been filled.
            if (command.equals(input) || !command.startsWith(input)) continue;
            String weather = book.current(island, now).map(o -> o.reading())
                    .filter(r -> wanted.contains(r.type())).map(r -> r.name()).orElse(null);
            long start = now;
            if (weather == null) {
                var next = book.forecasts(island, now).stream().filter(f -> wanted.contains(f.type())).findFirst();
                if (next.isEmpty() || next.get().seconds(now) > minutes * 60) continue;
                start = next.get().startsAt();
                weather = next.get().name();
            }
            if (start >= best) continue;
            best = start;
            String suffix = " on " + destination.name + " · Enter: " + command;
            String label = weather.substring(0, Math.min(weather.length(), 80 - suffix.length())) + suffix;
            result = new TextInputs.Hint(label, Tone.ACCENT, Optional.of(command));
        }
        return Optional.ofNullable(result);
    }
}
