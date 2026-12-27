package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.time.Instant;
import java.util.List;

/**
 * The meal eggs of the running Hoppity's Hunt that came again before the player found them, oldest first. The Rabbit
 * Hitman takes such eggs while he has a free slot. Absent outside a Hunt and while the profile is not known.
 *
 * @param profile the id of the profile they belong to
 */
@Experimental
public record MissedEggs(String profile, List<Egg> eggs) {
    public static final ValueKey<MissedEggs> KEY = ValueKey.of("world.hoppity_missed_eggs", MissedEggs.class);

    public MissedEggs {
        eggs = List.copyOf(eggs);
    }

    /**
     * @param at when the next egg of that meal took its place
     * @param sure the game ran on this profile from its spawn to its end without a find. False when the player was away
     *     for a part of it: another computer may have found it
     */
    @Experimental
    public record Egg(Instant at, boolean sure) {}
}
