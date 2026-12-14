package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.Optional;

/**
 * A day of the SkyBlock year as the sidebar shows it, for example {@code Late Winter 14th}. The
 * sidebar does not show the year.
 *
 * @param day day of the month, 1 to 31
 */
@Experimental
public record SkyblockDate(Season season, int day) {
    public SkyblockDate {
        Objects.requireNonNull(season, "season");
        if (day < 1 || day > 31) {
            throw new IllegalArgumentException("day out of range: " + day);
        }
    }

    /** Day of the year, 1 to 372 (twelve months of 31 days). */
    public int dayOfYear() {
        return season.ordinal() * 31 + day;
    }

    /** The twelve SkyBlock months, in calendar order. */
    @Experimental
    public enum Season {
        EARLY_SPRING("Early Spring"),
        SPRING("Spring"),
        LATE_SPRING("Late Spring"),
        EARLY_SUMMER("Early Summer"),
        SUMMER("Summer"),
        LATE_SUMMER("Late Summer"),
        EARLY_AUTUMN("Early Autumn"),
        AUTUMN("Autumn"),
        LATE_AUTUMN("Late Autumn"),
        EARLY_WINTER("Early Winter"),
        WINTER("Winter"),
        LATE_WINTER("Late Winter");

        private final String displayName;

        Season(String displayName) {
            this.displayName = displayName;
        }

        /** The name as the game writes it. */
        public String displayName() {
            return displayName;
        }

        /** The month with this display name, ignoring case. */
        public static Optional<Season> byName(String name) {
            for (Season season : values()) {
                if (season.displayName.equalsIgnoreCase(name.strip())) {
                    return Optional.of(season);
                }
            }
            return Optional.empty();
        }
    }
}
