package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;

/** Immutable view. Missing bodies stay on the timer but never leave a box behind.
 * @param immune seconds until it takes damage, 0 when it does or when that is not known
 * @param shield what {@link JawbusShield} says, or empty */
record RareCreature(Species species, boolean own, Instant firstSeen, OptionalLong health,
        long seconds, double distance, Optional<Box> box, long immune, String shield) {
    RareCreature(Species species, boolean own, Instant firstSeen, OptionalLong health,
            long seconds, double distance, Optional<Box> box, long immune) {
        this(species, own, firstSeen, health, seconds, distance, box, immune, "");
    }
}
