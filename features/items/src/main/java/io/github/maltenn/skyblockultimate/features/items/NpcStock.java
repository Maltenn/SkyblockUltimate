package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** How many of an item one player may buy from NPCs in a day. */
final class NpcStock {
    /** hypixel-skyblock.fandom.com, End Stone, revision 497783. */
    static final long USUAL = 640;
    /**
     * Mayor Diaz: "Increase daily NPC buy limits by 10x", Hypixel's election data. Not at Kiara and Sanger, who sell
     * single shards for coins: nobody buys 640 of those (docs/game/guides/mayors.md).
     */
    static final ValueKey<Boolean> SPREE = ValueKey.of("mayor.perk.shopping_spree.active", Boolean.class);

    private NpcStock() {}

    static long today(Values values) {
        return values.get(SPREE).orElse(false) ? 10 * USUAL : USUAL;
    }
}
