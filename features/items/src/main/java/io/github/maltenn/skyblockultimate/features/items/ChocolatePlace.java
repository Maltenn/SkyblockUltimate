package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * The place on the all-time chocolate leaderboard, which moves by a few places at nearly every look. So a change is
 * told against the place of the last line, at most once an hour, and the saved place stays until then.
 */
final class ChocolatePlace {
    private static final long QUIET = 3600;

    private record Seen(long place, long at) {}

    private final Settings settings;
    private final InstantSource clock;
    private final Tracker tracker;
    private final Alerts alerts;
    private final Values values;
    private final ValuePublisher<Long> published;

    ChocolatePlace(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        values = context.service(Values.class);
        published = context.own(values.publish(ChocolateFactory.PLACE));
        // Another profile has a place of its own.
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> published.clear()));
    }

    void read(Menu menu) {
        var found = place(menu);
        if (found.isEmpty() || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        long place = found.getAsLong();
        published.set(place);
        long now = clock.instant().getEpochSecond();
        var last = tracker.label("place").flatMap(ChocolatePlace::load).orElse(null);
        // A clock that was set back would make the last line lie in the future.
        if (last != null && last.at <= now) {
            long moved = last.place - place;
            if (moved == 0 || now - last.at < QUIET) return;
            if (settings.get(ChocolateFactory.PLACE_CHANGE)) {
                alerts.line("Chocolate place #" + Essence.number(place) + " \u00B7 " + (moved > 0 ? "up " : "down ")
                        + Essence.number(Math.abs(moved)) + " in "
                        + SkyblockCalendar.countdown(Duration.ofSeconds(now - last.at)), 4);
            }
        }
        tracker.setLabel("place", place + "|" + now);
    }

    private static OptionalLong place(Menu menu) {
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = FactoryPatterns.PLACE.compiled().matcher(line.strip());
                if (match.matches()) return OptionalLong.of(Long.parseLong(match.group("place").replace(",", "")));
            }
        }
        return OptionalLong.empty();
    }

    private static Optional<Seen> load(String label) {
        try {
            String[] parts = label.split("\\|");
            var seen = new Seen(Long.parseLong(parts[0]), Long.parseLong(parts[1]));
            return seen.place > 0 ? Optional.of(seen) : Optional.empty();
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException damaged) {
            return Optional.empty();
        }
    }
}
