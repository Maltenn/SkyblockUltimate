package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

// Both readings need a Crimson Isle recording.
final class VanquisherPatterns {
    /** Source: SkyHanni VanquisherApi.kt; OBSERVED */
    static final TextPattern SPAWNING = TextPattern.anchored("chat.combat.vanquisher_spawning",
            "Vanquisher", "\\s*A\\s+Vanquisher\\s+is\\s+spawning\\s+nearby[!.]?\\s*",
            "A Vanquisher is spawning nearby!", "A Vanquisher is spawning nearby");
    /** Source: SkyHanni VanquisherApi.kt; OBSERVED */
    static final TextPattern MOB = TextPattern.of("mob.combat.vanquisher", "Vanquisher", "Vanquisher");
    /** Source: SkyHanni VanquisherWaypointShare.kt; OBSERVED */
    static final TextPattern NOTE = TextPattern.of("chat.combat.vanquisher_share_note",
            "(?i).*vanquisher.*", "| Vanquisher", "Vanquisher",
            "Party > [MVP+] itsseth3: x: 100 y: 90 z: 10 | Vanquisher",
            "[MVP+] itsseth3: x: -10 y: 30 z: 22 | Vanquisher");
    static final List<TextPattern> ALL = List.of(SPAWNING, MOB, NOTE);

    private VanquisherPatterns() {}
}
