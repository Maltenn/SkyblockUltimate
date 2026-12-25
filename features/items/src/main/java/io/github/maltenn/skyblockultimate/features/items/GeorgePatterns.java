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

    /** Source: SkyHanni GeorgeHelper.kt george.taming-sixty needed-pet.loreline; OBSERVED */
    static final TextPattern WANTED = TextPattern.of("menu.george.wanted",
            "(?i) *(?<rarity>(?:un)?common|rare|epic|legendary|mythic) (?<pet>[a-z][a-z' -]*[a-z]) *",
            "  Mythic Enderman", "  Legendary Black Cat", "  Epic Rift Ferret", "  Epic Jellyfish",
            "  Rare Frost Wisp");

    /** Source: live recording 2026-12-14_09-51-05, Your Skills; VERIFIED */
    static final TextPattern TAMING = TextPattern.of("menu.your_skills.taming",
            "Taming (?<level>[IVXL]+|[0-9]{1,2})", "Taming LI");

    /** Source: live recording 2026-12-14_09-51-05, Your Skills; VERIFIED */
    static final TextPattern TAMING_XP = TextPattern.of("menu.your_skills.taming_xp",
            " *(?<xp>[0-9][0-9,]*(?:\\.[0-9]+)?)/[0-9][0-9,.]*[kM]?", "                          295,729,633/4.6M");

    /** Source: live recording 2026-12-14_09-51-05, Your Skills; VERIFIED */
    static final TextPattern TAMING_CAP = TextPattern.of("menu.your_skills.taming_cap",
            "Increase your Taming level cap by", "Increase your Taming level cap by");

    /**
     * The Pets menu without a search. Source: live recording 2026-12-14_09-51-05 (counter in front); VERIFIED.
     * The older form with the counter behind is in SkyHanni PetStoragePatterns.kt.
     */
    static final TextPattern PETS_PAGE = TextPattern.of("menu.pets.page",
            "(?:\\((?<page>[0-9]{1,2})/(?<pages>[0-9]{1,2})\\) )?Pets(?: \\((?<tail>[0-9]{1,2})/(?<tails>[0-9]{1,2})\\))?",
            "(1/3) Pets", "(2/3) Pets", "Pets", "Pets (1/3)");

    static final List<TextPattern> ALL = List.of(TITLE, OFFER, WANTED, TAMING, TAMING_XP, TAMING_CAP, PETS_PAGE);

    private GeorgePatterns() {
    }
}
