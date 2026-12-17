package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

// Neither expression accepts chat prefixes or colons.
final class CrimsonPatterns {
    /** Source: SkyHanni CrimsonMinibossRespawnTimer.kt; OBSERVED */
    static final TextPattern SPAWNING = TextPattern.anchored("chat.combat.crimson_miniboss_spawning",
            "Is Spawning", "\\s*BEWARE - (?<name>[A-Za-z]+(?: [A-Za-z]+)*) Is Spawning\\.\\s*",
            "BEWARE - Bladesoul Is Spawning.", "BEWARE - Barbarian Duke X Is Spawning.");
    /** Source: SkyHanni CrimsonMinibossRespawnTimer.kt; OBSERVED */
    static final TextPattern DOWN = TextPattern.anchored("chat.combat.crimson_miniboss_down",
            "DOWN!", "\\s*(?<name>[A-Za-z]+(?: [A-Za-z]+)*) DOWN!\\s*",
            "BLADESOUL DOWN!", "                 MAGE OUTLAW DOWN!");
    static final List<TextPattern> ALL = List.of(SPAWNING, DOWN);

    private CrimsonPatterns() {}
}
