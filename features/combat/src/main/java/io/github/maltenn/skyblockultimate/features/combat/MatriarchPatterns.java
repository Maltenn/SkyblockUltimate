package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class MatriarchPatterns {
    private MatriarchPatterns() {}

    /** Source: Skysoft SkyBlockLocationCatalog.kt and SkyHanni MatriarchHelper.kt; OBSERVED */
    static final TextPattern BELLY = TextPattern.of("sidebar.combat.matriarch_belly",
            "(?i)\\s*Belly of the Beast\\s*", "Belly of the Beast");

    /** Source: Skysoft SkyBlockLocationCatalog.kt; OBSERVED */
    static final TextPattern LAIR = TextPattern.of("sidebar.combat.matriarch_lair",
            "(?i)\\s*Matriarch['’]s Lair\\s*", "Matriarch's Lair");

    /** Source: SkyHanni HeavyPearlAchievement.kt pearls.bonus; OBSERVED */
    static final TextPattern CUBS = TextPattern.of("chat.combat.matriarch_cubs",
            "Your Matriarch Cubs attribute has granted you (?<count>[1-9][0-9]*) additional Heavy Pearls?!\\s*",
            "Your Matriarch Cubs attribute has granted you 1 additional Heavy Pearl!");

    /** Source: SkyHanni PlayerDeathManager.kt chat.player.death-nocolor; OBSERVED */
    static final TextPattern DEATH = TextPattern.anchored("chat.combat.matriarch_own_death", "☠",
            "\\s*☠ You \\S.*", " ☠ You burned to death.", " ☠ You were killed by Bladesoul.",
            " ☠ You fell into the void.");

    static final List<TextPattern> ALL = List.of(BELLY, LAIR, CUBS, DEATH);
}
