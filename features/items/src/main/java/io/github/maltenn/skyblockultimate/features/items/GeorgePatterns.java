package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class GeorgePatterns {
    /** Source: SkyHanni GeorgeHelper.kt; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.george.title", "Offer Pets", "Offer Pets");

    /** Source: no reference (George's offer lore; SkyHanni GeorgeHelper.kt reads only the title); UNVERIFIED */
    static final TextPattern OFFER = TextPattern.of("menu.george.offer",
            "(?i)[^0-9]*?(?<![\\w.,+-])(?<coins>(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)"
                    + "(?:\\.[0-9]+)?[km]?)\\s+coins\\b[^0-9]*",
            "Sell for 2,000 coins", "Offer: 1.5M Coins", "You will receive 10,000 coins!", "2k coins");

    /** Source: SkyHanni GeorgeHelper.kt, a line of the button in slot 41 that lists the pets for Taming 60; OBSERVED */
    static final TextPattern WANTED = TextPattern.of("menu.george.wanted",
            "\\s*(?<tier>(?:Unc|C)ommon|Rare|Epic|Legendary|Mythic) (?<pet>\\S[\\S ]*)",
            "  Mythic Enderman", "  Legendary Black Cat", "  Epic Rift Ferret", "  Epic Jellyfish", "  Rare Frost Wisp");

    static final List<TextPattern> ALL = List.of(TITLE, OFFER, WANTED);

    private GeorgePatterns() {
    }
}
