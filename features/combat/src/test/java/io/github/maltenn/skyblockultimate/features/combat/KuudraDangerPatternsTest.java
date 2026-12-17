package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class KuudraDangerPatternsTest {
    @Test
    void wholeNameOnly() {
        var pattern = KuudraDangerPatterns.DROPSHIP;
        for (String name : pattern.examples()) assertTrue(pattern.compiled().matcher(name).matches());
        assertTrue(pattern.compiled().matcher("DROPSHIP").matches());
        assertFalse(pattern.compiled().matcher("Dropship Pilot").matches());
        assertFalse(pattern.compiled().matcher("Inferno Magma Cube").matches());
    }
}
