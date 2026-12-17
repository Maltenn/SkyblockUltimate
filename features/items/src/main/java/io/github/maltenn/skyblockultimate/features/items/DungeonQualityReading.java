package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;
import java.util.OptionalInt;

final class DungeonQualityReading {
    static final int MAX = 50;

    private DungeonQualityReading() {}

    record Quality(int percent, OptionalInt tier, boolean shiny, int stars) {
        boolean max() {
            return percent == MAX;
        }
    }

    static Optional<Quality> read(SkyblockItem item) {
        if (item.pet().isPresent()) {
            return Optional.empty();
        }
        return item.number("baseStatBoostPercentage").map(roll -> new Quality(
                roll.intValue(),
                item.number("item_tier").map(n -> OptionalInt.of(n.intValue())).orElseGet(OptionalInt::empty),
                item.number("is_shiny").map(Number::intValue).orElse(0) == 1,
                item.stars()));
    }

    static Optional<String> floors(int tier) {
        return switch (tier) {
            case 0 -> Optional.of("Entrance");
            case 1, 2, 3 -> Optional.of("F" + tier);
            case 4, 5, 6, 7 -> Optional.of("F" + tier + "/M" + (tier - 3));
            case 8, 9, 10 -> Optional.of("M" + (tier - 3));
            default -> Optional.empty();
        };
    }
}
