package io.github.maltenn.skyblockultimate.api.track;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Locale;
import java.util.Optional;

/**
 * A stretch of time a {@link Tracker} can answer for. Days, weeks (from Monday) and months follow the clock of the
 * player's computer; a mayor's term runs from one election result to the next. Only the current one of each is kept.
 */
@Experimental
public enum TrackPeriod {
    SESSION("This session"),
    TODAY("Today"),
    WEEK("This week"),
    MONTH("This month"),
    MAYOR("This mayor"),
    TOTAL("All time");

    private final String title;

    TrackPeriod(String title) {
        this.title = title;
    }

    /** What a card calls it. */
    public String title() {
        return title;
    }

    /** The name in settings, commands and saved files, such as {@code today}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<TrackPeriod> of(String id) {
        for (TrackPeriod period : values()) {
            if (period.id().equalsIgnoreCase(id)) {
                return Optional.of(period);
            }
        }
        return Optional.empty();
    }

    /** The next one, starting over after the last. */
    public TrackPeriod next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
