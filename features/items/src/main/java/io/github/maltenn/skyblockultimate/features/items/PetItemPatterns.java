package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Lines on a pet that tell what Kat or its pet item can still do for it. */
final class PetItemPatterns {
    /** A pet in the Pets menu that is not equipped. Source: live recording 2026-12-14 (all 218 of them); VERIFIED */
    static final TextPattern SUMMON = TextPattern.of("menu.pets.summon", "Left-click to summon!", "Left-click to summon!");

    private PetItemPatterns() {}

    /** Source: live recording 2026-12-14 (Pets, collections, Auction House); VERIFIED */
    static final TextPattern KAT = TextPattern.anchored("item.pet.kat", " at Kat in ",
            "Can be upgraded at Kat in The Hub!", "Can be upgraded at Kat in The Hub!");
    /** Source: Feesh InventoryItemPickupPublisher.kt (her Abiphone call); OBSERVED */
    static final TextPattern DONE = TextPattern.anchored("chat.items.kat_done", "I've finished training your ",
            "\\[NPC] Kat: ✆ Hi! I've finished training your (?<pet>[^!]+)!.*",
            "[NPC] Kat: ✆ Hi! I've finished training your Guardian!");
    /** Source: Feesh InventoryItemPickupPublisher.kt; OBSERVED */
    static final TextPattern COLLECTED = TextPattern.anchored("chat.items.kat_collected", "I was able to upgrade your pet ",
            "\\[NPC] Kat: I was able to upgrade your pet (?<pet>.+) to .*",
            "[NPC] Kat: I was able to upgrade your pet Guardian to LEGENDARY.");
    /** Source: live recording 2026-12-14 (Pets); VERIFIED */
    static final TextPattern FAVORITE = TextPattern.anchored("menu.pet.favorite", "⭐ [Lvl ",
            "⭐ \\[Lvl .+", "⭐ [Lvl 100] Mooshroom Cow", "⭐ [Lvl 98] Mole");
    /** The icon "Pet Score Rewards". Source: live recordings 2026-12-14 and 2026-12-17 (Pets); VERIFIED */
    static final TextPattern SCORE_STEP = TextPattern.anchored("menu.pet.score_step", " Score: +",
            "(?<score>[\\d,]+) Score: \\+(?<find>\\d+) Magic Find(?: «)?",
            "10 Score: +1 Magic Find", "325 Score: +10 Magic Find «");
    /** Source: live recordings 2026-12-14 and 2026-12-17 (Pets); VERIFIED */
    static final TextPattern SCORE = TextPattern.anchored("menu.pet.score", "Your Pet Score: ",
            "Your Pet Score: (?<score>[\\d,]+)", "Your Pet Score: 330");
    /**
     * Source: live recording 2026-12-14 (Rare Combat, Rare Farming, Rare Mining, Epic Fishing, Epic Foraging) and
     * Feesh FishingProfitDrops.kt; OBSERVED. The urns and the boosts for all skills have no reference in this line.
     */
    static final TextPattern GROWTH = TextPattern.of("item.pet.growth_item",
            "(?:[A-Z][a-z]+ )?(?:Combat|Farming|Fishing|Foraging|Mining|All Skills) (?:Growth|Exp) (?:Super-)?Boost"
                    + "|(?:Cretan|Hephaestus) Urn",
            "Rare Combat Growth Boost", "Uncommon Foraging Growth Boost", "Epic Fishing Growth Boost", "Cretan Urn");
}
