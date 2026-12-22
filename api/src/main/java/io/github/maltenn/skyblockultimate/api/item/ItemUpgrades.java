package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Optional;

/** Costs in star order, starting at one. Unknown items have no entries. */
@Experimental
public interface ItemUpgrades {
    List<List<UpgradeCost>> starCosts(String id);

    Optional<Prestige> prestige(String id);

    Optional<String> previousTier(String id);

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
