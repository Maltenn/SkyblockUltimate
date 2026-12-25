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
     * A rarity line on a pet in the Auction House; the Pets menu has none, and no reference mod reads one
     * (they take the rarity from petInfo or the name colour). Source: live recording 2026-12-17, no reference; UNVERIFIED
     */
    public static final TextPattern TIER = TextPattern.of("pet.rarity",
            "(?<tier>[A-Z ]+) PET", "LEGENDARY PET");
}
