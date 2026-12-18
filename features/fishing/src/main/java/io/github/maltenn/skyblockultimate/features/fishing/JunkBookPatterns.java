package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class JunkBookPatterns {
    private JunkBookPatterns() {}

    /** Source: Feesh ItemUtils.kt (first lore line of a book) and Items.kt examples;
     * name and level shape from SkyHanni EnchantParser.kt; OBSERVED */
    static final TextPattern ENCHANT = TextPattern.of("lore.fishing.book_enchant",
            "(?<name>[A-Za-z][A-Za-z'-]*(?: [A-Za-z'-]+)*) (?<level>X|IX|IV|VI{0,3}|I{1,3}|[0-9]{1,2})",
            "Corruption I", "Corruption 1", "Frail VI", "No Pain No Gain I", "Ultimate Wise V",
            "Bane of Arthropods 7", "Bobbin' Time III", "Triple-Strike V");

    static final List<TextPattern> ALL = List.of(ENCHANT);
}
