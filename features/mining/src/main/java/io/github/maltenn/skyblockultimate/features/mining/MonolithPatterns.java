package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class MonolithPatterns {
    static final String PREFIX = "MONOLITH! You found a mysterious Dark Monolith and were rewarded ";

    /** Source: SkyHanni DarkMonolithFeatures.kt mining.dwarves.darkmonolith.drop.chat.colorless; OBSERVED.
     * The powder symbol may be any glyph. The {@code other} branch (Rock the Fish) has no reference: UNVERIFIED. */
    static final TextPattern FOUND = TextPattern.anchored("chat.mining.monolith", "MONOLITH!",
            PREFIX + "(?:(?=\\d)(?:(?<coins>\\d[\\d,]{0,17}) Coins(?: and (?=\\d)|(?=!$)))?"
                    + "(?:(?<powder>\\d[\\d,]{0,17}) (?:\\S )?Mithril Powder)?|(?<other>.+))!",
            PREFIX + "50,000 Coins!", PREFIX + "2,500 Coins and 1,000 ᠅ Mithril Powder!",
            PREFIX + "100 ᠅ Mithril Powder!", PREFIX + "3,000 ᠅ Mithril Powder!");

    private MonolithPatterns() {}
}
