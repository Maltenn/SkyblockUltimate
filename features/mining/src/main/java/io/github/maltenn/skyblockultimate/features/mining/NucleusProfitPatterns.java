package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class NucleusProfitPatterns {
    /** Source: SkyHanni CrystalNucleusApi.kt (mining.crystalnucleus.loot.start); OBSERVED */
    static final TextPattern LOOT = TextPattern.anchored("chat.mining.nucleus_loot",
            "CRYSTAL NUCLEUS LOOT BUNDLE", "\\s*CRYSTAL NUCLEUS LOOT BUNDLE.*", "  CRYSTAL NUCLEUS LOOT BUNDLE");

    // ChestPatterns.REWARD overlaps here but misses the 10x Name form.
    /** Source: SkyHanni CrystalNucleusApi.kt (getLoot) with ItemUtils.kt readItemAmount (item.amount.front, item.amount.behind, item.enchantedbook); OBSERVED */
    static final TextPattern REWARD = TextPattern.of("chat.mining.nucleus_reward",
            "\\s{4,}+(?!REWARDS\\b)(?:\\+?(?<front>\\d[\\d,]*)[xX]? )?"
                    + "(?:[^\\p{L}\\d\\s]\\uFE0F? )?(?<item>\\p{L}.*?)(?: [xX](?<amount>\\d[\\d,]*))?\\s*",
            "    ⸕ Fine Amber Gemstone", "    ❈ Flawed Amethyst Gemstone x4", "    FTX 3070", "    Pickonimbus 2000",
            "    10x Glacite Jewel", "    8x Enchanted Pork", "    Enchanted Book (Lapidary I)",
            "    Enchanted Book (Fortune IV)", "    Enchanted Book", "    Gemstone Powder x2,500",
            "    Mithril Powder x2,500", "    +800 HOTM Experience", "    Wishing Compass x3", "    Treasurite",
            "    \uE015 Fine Amber Gemstone");

    static final TextPattern PROFESSOR = io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns.PROFESSOR;

    /** Source: SkyHanni AttributeShardsData.kt (caught.shards); OBSERVED */
    static final TextPattern BAL_SHARD = TextPattern.anchored("chat.mining.bal_shard", "Bal Shard",
            "You caught (?:a |x(?<count>\\d{1,3}) )Bal Shards?!", "You caught a Bal Shard!", "You caught x2 Bal Shards!");

    static final List<TextPattern> ALL = List.of(LOOT, REWARD, PROFESSOR, BAL_SHARD);

    private NucleusProfitPatterns() {}
}
