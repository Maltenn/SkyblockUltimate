package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DragonKindTest {
    @Test
    void names() {
        for (String name : new String[]{"Superior", "SUPERIOR", "(Superior)", "Superior Dragon", " (superior dragon) "}) {
            assertEquals(DragonKind.SUPERIOR, DragonKind.of(name));
        }
        assertEquals(DragonKind.UNKNOWN, DragonKind.of("Alive!"));
        for (var kind : DragonKind.values()) {
            assertEquals(kind, DragonKind.of(kind.id()));
            assertEquals(kind, DragonKind.of(kind.label()));
        }
    }
}
