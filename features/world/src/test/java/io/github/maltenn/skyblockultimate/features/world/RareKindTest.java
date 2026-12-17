package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RareKindTest {
    @Test
    void knownAndExtraNames() {
        var extras = RareKind.extras("  Bronze Dragon , Gorgon, ");
        for (var kind : RareKind.values()) {
            if (kind == RareKind.OTHER_RARE) continue;
            assertEquals(kind, RareKind.of(kind.word.toUpperCase(java.util.Locale.ROOT)).orElseThrow());
            assertEquals(kind, RareKind.match("Fierce " + kind.word, extras).orElseThrow());
        }
        assertEquals(RareKind.OTHER_RARE, RareKind.match("Ancient BRONZE Dragon", extras).orElseThrow());
        assertEquals(RareKind.OTHER_RARE, RareKind.match("gorgon", extras).orElseThrow());
        assertTrue(RareKind.match("Gorgon Hunter", extras).isEmpty());
        assertTrue(RareKind.of("Harpy").isEmpty());
    }
}
