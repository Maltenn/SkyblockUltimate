package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;

/** @param immune seconds until it takes damage, 0 when it does or when that is not known
 * @param shield what {@link JawbusShield} says, or empty */
record Fight(int mobId, Species species, boolean own, OptionalLong health, OptionalLong maximum,
             Optional<Instant> firstHit, double distance, boolean visible, long immune, String shield) {
    Fight(int mobId, Species species, boolean own, OptionalLong health, OptionalLong maximum,
          Optional<Instant> firstHit, double distance, boolean visible, long immune) {
        this(mobId, species, own, health, maximum, firstHit, distance, visible, immune, "");
    }

    long seconds(Instant now) {
        return firstHit.map(start -> Math.max(0, Duration.between(start, now).getSeconds())).orElse(0L);
    }

    double percent() {
        return health.isPresent() && maximum.orElse(0) > 0
                ? Math.clamp(100.0 * health.getAsLong() / maximum.getAsLong(), 0, 100) : -1;
    }
}
