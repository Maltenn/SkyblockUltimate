package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PestLootPatterns {
    /** Source: SkyHanni PestApi.kt (chat.pest-death); OBSERVED */
    static final TextPattern LOOT = TextPattern.anchored("chat.garden.pest_loot", "for killing a",
            "You received (?<amount>[1-9][\\d,]{0,11})x (?<item>.+?) for killing an? (?<pest>[A-Z][A-Za-z ]*?)!",
            "You received 7x Enchanted Potato for killing a Locust!",
            "You received 6x Enchanted Cocoa Beans for killing a Moth!",
            "You received 64x Enchanted Sugar for killing a Mosquito!");

    /** Source: SkyHanni PestProfitTracker.kt (raredrop); OBSERVED */
    static final TextPattern RARE = TextPattern.anchored("chat.garden.pest_rare_drop", " DROP! ",
            "(?<kind>RARE|PET) DROP! (?<item>.+?)(?: x(?<amount>[1-9][\\d,]{0,11}))? "
                    + "\\((?:\\+(?<bonus>\\d[\\d,]*(?:\\.\\d+)?)[☘\\p{Co}]?|Cocoaleech)\\)",
            "RARE DROP! Mutant Nether Wart x9 (+134)",
            "PET DROP! Slug (+78)", "PET DROP! Slug (+140)", "PET DROP! Slug (+145)",
            "RARE DROP! Wings of Harmony Vinyl (+139.5)",
            "RARE DROP! Not Just a Pest Vinyl (Cocoaleech)",
            "RARE DROP! DynaMITES Vinyl (+130)");

    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    static final TextPattern SHARD_CHARMED = TextPattern.anchored("chat.garden.pest_shard_charmed", "CHARM!",
            "CHARM! You charmed the [A-Za-z ]{1,40} and received (?<amount>[1-9][\\d,]{0,11}) "
                    + "(?<pest>[A-Z][A-Za-z ]{1,30}) Shards?!",
            "CHARM! You charmed the Praying Mantis and received 1 Praying Mantis Shard!",
            "CHARM! You charmed the Mosquito and received 12 Mosquito Shards!");

    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    static final TextPattern SHARD_CAUGHT = TextPattern.anchored("chat.garden.pest_shard_caught", "You caught",
            "(?:LASSO! )?You caught (?:an? )?(?:x(?<amount>[1-9][\\d,]{0,11}) )?"
                    + "(?<pest>[A-Z][A-Za-z ]{1,30}) Shards?!",
            "LASSO! You caught x2 Dragonfly Shards!", "You caught a Firefly Shard!");

    static final List<TextPattern> ALL = List.of(LOOT, RARE, SHARD_CHARMED, SHARD_CAUGHT);

    private PestLootPatterns() {}
}
