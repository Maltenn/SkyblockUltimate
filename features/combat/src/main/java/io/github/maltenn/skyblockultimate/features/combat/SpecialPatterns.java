package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SpecialPatterns {
    // The mark and tail are obfuscated (§k) letters, plain "a". Feesh's comment holds a captured tag;
    // SkyHanni filter.basic reads the same shape. Trailing glyph groups as on Feesh's Jawbus tags.
    /** Source: Feesh EntityUtils.kt (captured corrupted Squid tag), SkyHanni MobFilter.kt (filter.basic); OBSERVED */
    static final TextPattern CORRUPTED = TextPattern.of("mob.combat.corrupted",
            "(?:\\[Lv(?<level>\\d{1,9})] +)?(?:[^\\p{L}\\p{N}\\s\\[]+ +)*"
                    + "(?<mark>\\S)Corrupted (?<name>\\S(?:.*?\\S)??)(?<tail>\\S)(?: ᛤ)?"
                    + "(?: [\\d.,]+[kKmMbB]?(?:/[\\d.,]+[kKmMbB]?)?[❤\\x{e000}-\\x{f8ff}]?)?(?: [^\\p{L}\\p{N}\\s]+)*",
            "[Lv90] aCorrupted Zombiea 6,000/6,000❤", "[Lv1] aCorrupted Zombiea ᛤ 2.1K/3k❤",
            "[Lv10] ⚓☃ aCorrupted Sea Guardiana 4,250/5,000",
            "[Lv12] ◆Corrupted Flaming Spider◆ 1,800/1,800❤", "aCorrupted Zombiea",
            "[Lv1] ⚓☮ aCorrupted Squida 300/300❤");

    // SkyHanni allows any one glyph before the rune name and text after ") ": both are accepted here.
    /** Source: SkyHanni ChatFilter.kt (slayer rune drops); OBSERVED */
    static final TextPattern RUNE_DROP = TextPattern.anchored("chat.combat.rune_drop", "Rune",
            "(?<rarity>RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS) DROP! +\\(?"
                    + "(?:(?<count>\\d{1,3})x )?(?:[^\\w\\s()] )?(?<rune>[A-Z][\\w' ]*?) Rune (?<tier>I{1,3})\\)?"
                    + "(?: \\(\\+[\\d,]+%? ?[✯\uE01A] Magic Find\\))? *",
            "VERY RARE DROP!  (◆ Pestilence Rune I)", "VERY RARE DROP!  (◆ Bite Rune I)",
            "VERY RARE DROP!  (◆ Endersnake Rune I)", "VERY RARE DROP!  (◆ End Rune I)",
            "VERY RARE DROP!  (◆ End Rune I) (+124% ✯ Magic Find)", "VERY RARE DROP!  (◆ End Rune I) (+124%\uE01A Magic Find)");

    static final List<TextPattern> ALL = List.of(CORRUPTED, RUNE_DROP);
}
