package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.Rarity;

/**
 * New information about the summoned pet. Level zero and negative XP fields mean unknown.
 * XP is within this level. Missing rarity and item are null, an empty item means no item.
 * A dismissal can be unnamed when the tab explicitly shows no pet.
 */
@Experimental
public record PetReading(String name, int level, Rarity rarity, double xp, double required,
                         double percent, String item, boolean max, boolean dismissed) implements Event {
    public static PetReading identity(String name, int level, boolean dismissed) {
        return new PetReading(name, level, null, -1, -1, -1, null, false, dismissed);
    }
}
