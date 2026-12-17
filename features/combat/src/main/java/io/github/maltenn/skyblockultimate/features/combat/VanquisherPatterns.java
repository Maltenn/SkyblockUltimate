package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

// Both readings need a Crimson Isle recording.
final class VanquisherPatterns {
    static final TextPattern SPAWNING = TextPattern.anchored("chat.combat.vanquisher_spawning",
            "Vanquisher", "\\s*A\\s+Vanquisher\\s+is\\s+spawning\\s+nearby[!.]?\\s*",
            "A Vanquisher is spawning nearby!", "A Vanquisher is spawning nearby");
    static final TextPattern MOB = TextPattern.of("mob.combat.vanquisher", "Vanquisher", "Vanquisher");
    static final List<TextPattern> ALL = List.of(SPAWNING, MOB);

    private VanquisherPatterns() {}
}
