package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class SparkTexturesTest {
    @Test
    void extrasExtendTheReferenceSkin() {
        String hash = "7b3328d3e9d710420322555b17239307f12270adf81bf63afc50faa04b5c06e1";
        assertTrue(SparkTextures.of("").contains(hash));
        assertEquals(Set.of(hash, "ab", "cd"), SparkTextures.of(" Ab, , CD ,, ab "));
    }
}
