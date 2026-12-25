package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

final class DungeonQualityReading {
    static final int MAX = 50;
    private static final int M7 = 10;
    /**
     * Pieces whose best roll from M7 costs many times the same piece without it. Measured by us over all Buy It Now offers
     * of Hypixel's open auction data (docs/prices.md says how and with which numbers); add a piece only with such a measurement.
     */
    private static final Set<String> SOUGHT = Set.of("SKELETON_MASTER_CHESTPLATE");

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

    /** Whether players look for exactly this drop: a wanted piece with the best roll from the highest floor. */
    static boolean sought(SkyblockItem item) {
        return SOUGHT.contains(item.id()) && read(item)
                .filter(q -> q.max() && q.tier().isPresent() && q.tier().getAsInt() == M7).isPresent();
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
