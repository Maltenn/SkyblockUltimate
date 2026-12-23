package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/** Costs in star order, starting at one. Unknown items have no entries. */
@Experimental
public interface ItemUpgrades {
    /** Base salvage returns from the item list. Empty when unavailable. */
    @Experimental
    default List<UpgradeCost> salvages(String id) {
        return List.of();
    }

    /** Catalogue dye colour (0xRRGGBB), even for items without a category. */
    @Experimental
    default OptionalInt defaultColor(String id) {
        return OptionalInt.empty();
    }

    List<List<UpgradeCost>> starCosts(String id);

    Optional<Prestige> prestige(String id);

    Optional<String> previousTier(String id);

    /**
     * What unlocking each gem slot costs, by the slot name item data uses ({@code SAPPHIRE_1} is the
     * second Sapphire slot). A slot that is open from the start has an empty list, one with unreadable costs is
     * absent, and an item without slots or an unknown item has no entries.
     */
    @Experimental
    default Map<String, List<UpgradeCost>> gemSlotCosts(String id) {
        return Map.of();
    }

    @Experimental
    default Optional<CatalogFacts> facts(String id) {
        return Optional.empty();
    }

    default Optional<MuseumEntry> museum(String id) {
        return Optional.empty();
    }

    /** Immutable snapshot, including all memberships for shared pieces. */
    default List<MuseumEntry> museumEntries() {
        return List.of();
    }
}
