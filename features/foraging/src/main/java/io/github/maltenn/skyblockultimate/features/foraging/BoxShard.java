package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.Rarity;
import java.util.Optional;
import java.util.OptionalInt;

record BoxShard(String name, String id, long owned, int level, OptionalInt need, Optional<Rarity> rarity,
                boolean locked, boolean maxed, int page, int slot) {
    BoxShard onPage(int number) {
        return new BoxShard(name, id, owned, level, need, rarity, locked, maxed, number, slot);
    }

    OptionalInt toMax() {
        if (maxed) return OptionalInt.of(0);
        if (rarity.isEmpty() || need.isEmpty()) return OptionalInt.empty();
        return ShardLevels.toMax(rarity.get(), level, need.getAsInt());
    }

    boolean ready(long amount) {
        return !locked && !maxed && need.isPresent() && amount >= need.getAsInt();
    }
}
