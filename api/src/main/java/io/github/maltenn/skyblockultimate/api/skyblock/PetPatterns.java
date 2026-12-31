package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared by the summoned pet reader and the Pets menu ownership check. */
@Experimental
public final class PetPatterns {
    private PetPatterns() {}

    private static final String LEVEL = "\\[Lvl (?<level>[1-9]\\d{0,2}(?:,\\d{3}){0,2})] ";
    private static final String NAME = "(?:\\[\\d+✦] )?(?<name>[\\p{L}0-9.'’ &-]{1,64}?)(?: ✦)?";
    public static final String PET = "(?:" + LEVEL + ")?" + NAME + "!";
    /**
     * A pet's name in the tab widget and on a Pets menu stack, where a favourite has a star in front.
     * Source: SkyHanni PetStoragePatterns.kt, live recording 2026-12-17; OBSERVED
     */
    public static final TextPattern LABEL = TextPattern.of("pet.label", "(?:⭐ ?)?" + LEVEL + NAME,
            "[Lvl 8] Squid", "[Lvl 200] [122✦] Golden Dragon", "[Lvl 67] T-Rex", "[Lvl 100] Chicken ✦",
            "[Lvl 100] Wither Skeleton", "⭐ [Lvl 100] Ender Dragon");
    /**
     * A repeated line can carry a count after the button. Source: Skyblocker AutopetFilterTest.java,
     * SkyHanni PetStoragePatterns.kt; OBSERVED
     */
    public static final TextPattern AUTOPET = TextPattern.anchored("chat.pet.autopet", "Autopet equipped your ",
            "Autopet equipped your " + PET + "(?: VIEW RULE(?: \\(\\d+\\))?)?", "Autopet equipped your [Lvl 85] Tiger! VIEW RULE",
            "Autopet equipped your [Lvl 100] Rabbit ✦! VIEW RULE", "Autopet equipped your [Lvl 200] [335✦] Golden Dragon! VIEW RULE");
    /**
     * The Pets menu without a search. Source: live recording 2026-12-14_09-51-05 (counter in front); VERIFIED.
     * The older form with the counter behind is in SkyHanni PetStoragePatterns.kt.
     */
    public static final TextPattern PAGE = TextPattern.of("menu.pets.page",
            "(?:\\((?<page>[0-9]{1,2})/(?<pages>[0-9]{1,2})\\) )?Pets(?: \\((?<tail>[0-9]{1,2})/(?<tails>[0-9]{1,2})\\))?",
            "(1/3) Pets", "(2/3) Pets", "Pets", "Pets (1/3)");
    /**
     * A rarity line on a pet in the Auction House; the Pets menu has none, and no reference mod reads one
     * (they take the rarity from petInfo or the name colour). Source: live recording 2026-12-17, no reference; UNVERIFIED
     */
    public static final TextPattern TIER = TextPattern.of("pet.rarity",
            "(?<tier>[A-Z ]+) PET", "LEGENDARY PET");
}
