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

    /** Source: SkyHanni CrystalNucleusChatFilter.kt (filter.crystalnucleus.precursor.submitted); OBSERVED */
    static final TextPattern PROFESSOR = TextPattern.anchored("chat.mining.professor_part", "Professor Robot",
            "\\[NPC] Professor Robot: (?:Thanks for bringing me the (?<part>.+?)! Bring me (?<left>\\d|one) more components?.*"
                    + "|(?<all>You've brought me all of the components).*|(?<wait>Wait a minute\\. This will work just fine\\.).*)",
            "[NPC] Professor Robot: Thanks for bringing me the Synthetic Heart! Bring me 5 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Robotron Reflector! Bring me 5 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Superlite Motor! Bring me 4 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Synthetic Heart! Bring me 3 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the FTX 3070! Bring me 2 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Electron Transmitter! Bring me one more component to fix the giant!",
            "[NPC] Professor Robot: You've brought me all of the components!",
            "[NPC] Professor Robot: You've brought me all of the components... I think? To be honest, I kind of lost count...",
            "[NPC] Professor Robot: Wait a minute. This will work just fine.");

    static final List<TextPattern> ALL = List.of(LOOT, REWARD, PROFESSOR);

    private NucleusProfitPatterns() {}
}
