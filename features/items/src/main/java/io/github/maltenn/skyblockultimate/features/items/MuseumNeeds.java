package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Set;

/** The pieces a Museum page showed as missing on this profile. What no page has shown is not in it. */
record MuseumNeeds(Set<String> pieces, MuseumChains chains) {
    static final ValueKey<MuseumNeeds> KEY = ValueKey.of("items.museum_needs", MuseumNeeds.class);

    /** Whether this very copy could still go to the Museum. */
    boolean wants(SkyblockItem item) {
        return !MuseumTooltip.donated(item) && pieces.contains(chains.base(item.id()));
    }
}
