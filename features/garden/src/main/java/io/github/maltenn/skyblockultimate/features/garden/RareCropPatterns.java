package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RareCropPatterns {
    /** Source: SkyHanni RareCropTracker.kt and GardenBurrowingSporesNotifier.kt,
     * Skyblocker RareCropFilter.java and SkyBlockIcons.java, Skysoft ProfitDropMessages.kt; OBSERVED */
    static final TextPattern CROP = TextPattern.anchored("chat.garden.rare_crop", "RARE CROP! ",
            "(?<very>VERY )?RARE CROP! ++(?<item>[^()]+?)"
                    + "(?: +\\(\\+(?<bonus>\\d[\\d,]*(?:\\.\\d+)?) *[☘\\p{Co}]?\\))?"
                    + "(?<donated> +\\(automatically donated\\))?(?: +\\([^()]*\\))*",
            "RARE CROP! Cropie (+97)", "RARE CROP! Cane Knot (+137.6)",
            "RARE CROP! Seasoning (+115) (automatically donated)",
            "VERY RARE CROP! Burrowing Spores", "RARE CROP! Cropie (+97\uE02B)",
            "RARE CROP! Cane Knot (+137.6\uE02B)",
            "RARE CROP! Seasoning (+115\uE02B) (automatically donated)");

    /** Within the joined lore of one worn piece. Source: NotEnoughUpdates-REPO items/MELON_HELMET.json and the other
     * farming armor (MIT); OBSERVED */
    static final TextPattern ARMOR_CHANCE = TextPattern.of("item.lore.garden.armor_drop",
            "ha(?:s|ve) a (?<chance>\\d{1,2}(?:\\.\\d{1,5})?)% chance of dropping a (?<drop>[A-Z][a-z]+)",
            "has a 0.03% chance of dropping a Cropie", "have a 0.01% chance of dropping a Squash",
            "has a 0.005% chance of dropping a Fermento", "have a 0.002% chance of dropping a Helianthus");

    /** The worn pieces a set counts, in its bonus line. Source: NotEnoughUpdates-REPO items/FERMENTO_HELMET.json (MIT); OBSERVED */
    static final TextPattern ARMOR_PIECES = TextPattern.of("item.lore.garden.armor_pieces",
            "Tiered Bonus: (?<bonus>[A-Z][A-Za-z ]+) \\((?<pieces>[0-4])/4\\)",
            "Tiered Bonus: Cropier Crops (0/4)", "Tiered Bonus: Mento Fermento (0/4)", "Tiered Bonus: Feast (0/4)");

    /** One set that counts as others. Source: NotEnoughUpdates-REPO items/HELIANTHUS_HELMET.json (MIT); OBSERVED */
    static final TextPattern ARMOR_COMBINES = TextPattern.of("item.lore.garden.armor_combines",
            "Tiered Bonuses of wearing (?<pieces>[0-4]) pieces? of the",
            "Tiered Bonuses of wearing 0 pieces of the");

    static final List<TextPattern> ALL = List.of(CROP, ARMOR_CHANCE, ARMOR_PIECES, ARMOR_COMBINES);

    private RareCropPatterns() {}
}
