package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.Rarity;
import java.util.List;
import java.util.Optional;

/** Unknown numeric readings use -1. A non-syphonable shard has no level. */
record AttributeEntry(String name, String shard, String id, Optional<Rarity> rarity, int number,
                      Optional<String> category, int level, int need, int toMax, Optional<Boolean> enabled,
                      boolean syphonable, int slot) {
    static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    boolean maxed() {
        return ShardLevels.maxed(level);
    }

    AttributeEntry update(int nextLevel, int remaining, int total, Optional<Boolean> state) {
        return new AttributeEntry(name, shard, id, rarity, number, category, nextLevel, remaining, total,
                state, syphonable, slot);
    }
}
