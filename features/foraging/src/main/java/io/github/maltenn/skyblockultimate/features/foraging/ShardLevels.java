package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;

final class ShardLevels {
    private ShardLevels() {}

    // In this order each one needs five more Hunting levels to be syphoned, Common none.
    // Syphon costs for levels I through X, docs/game/fishing-foraging-hunting.md (Hunting).
    enum Rarity {
        COMMON(1, 3, 5, 6, 7, 8, 10, 14, 18, 24),
        UNCOMMON(1, 2, 3, 4, 5, 6, 7, 8, 12, 16),
        RARE(1, 2, 3, 3, 4, 4, 5, 6, 8, 12),
        EPIC(1, 1, 2, 2, 3, 3, 4, 4, 5, 7),
        LEGENDARY(1, 1, 1, 2, 2, 2, 3, 3, 4, 5);

        private final int[] costs;

        Rarity(int... costs) {
            this.costs = costs;
        }

        /** "Epic" in the rarity's own colour. */
        Span word() {
            return new Span(name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT),
                    new ColorRef.Fixed(0xFF000000 | io.github.maltenn.skyblockultimate.api.item.Rarity.valueOf(name()).rgb()), false);
        }

        static Optional<Rarity> fromLetter(String letter) {
            for (var rarity : values()) {
                if (rarity.name().substring(0, 1).equalsIgnoreCase(letter)) return Optional.of(rarity);
            }
            return Optional.empty();
        }

        static Optional<Rarity> fromWord(String word) {
            for (var rarity : values()) {
                if (rarity.name().equals(word.toUpperCase(Locale.ROOT))) return Optional.of(rarity);
            }
            return Optional.empty();
        }
    }

    static boolean maxed(int level) {
        return level == 10;
    }

    static OptionalInt toMax(Rarity rarity, int level, int need) {
        if (level < 0 || level > 10 || need < 0) return OptionalInt.empty();
        if (maxed(level)) return need == 0 ? OptionalInt.of(0) : OptionalInt.empty();
        if (need > rarity.costs[level]) return OptionalInt.empty();
        int sum = need;
        for (int i = level + 1; i < rarity.costs.length; i++) sum += rarity.costs[i];
        return OptionalInt.of(sum);
    }
}
