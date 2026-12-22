package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class AshfangPatterns {
    private AshfangPatterns() {}

    /** Source: SkyHanni AshfangManager.kt onMobSpawn; OBSERVED */
    static final TextPattern FAMILY = TextPattern.of("mob.combat.ashfang_family",
            "Ashfang(?: (?=.)|$)(?<kind>Follower|Underling|Acolyte|)",
            "Ashfang", "Ashfang Follower", "Ashfang Underling", "Ashfang Acolyte");

    /** Source: SkyHanni AshfangFreezeCooldown.kt ashfang.freeze.cryogenic; OBSERVED.
     * No REGEX-TEST there. Numbers exercise variants of its unrestricted damage field. */
    static final TextPattern FREEZE = TextPattern.anchored("chat.combat.ashfang_freeze", "Cryogenic Blast",
            "Ashfang Follower's Cryogenic Blast hit you for (?<damage>.+) damage!",
            "Ashfang Follower's Cryogenic Blast hit you for 1,234 damage!",
            "Ashfang Follower's Cryogenic Blast hit you for 25,000.5 damage!",
            "Ashfang Follower's Cryogenic Blast hit you for 3.2k damage!");

    /** Source: SkyHanni PlayerDeathManager.kt chat.player.death-nocolor; OBSERVED.
     * Combines the own-death form with the four Ashfang names. */
    static final TextPattern OWN_DEATH = TextPattern.anchored("chat.combat.ashfang_own_death", "Ashfang",
            "\\s*☠ You were killed by Ashfang(?: Follower| Underling| Acolyte)?\\.",
            " ☠ You were killed by Ashfang.", "☠ You were killed by Ashfang Follower.",
            "☠ You were killed by Ashfang Underling.", "☠ You were killed by Ashfang Acolyte.");
}
