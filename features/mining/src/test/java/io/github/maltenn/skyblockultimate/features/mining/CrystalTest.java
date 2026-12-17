package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrystalTest {
    @Test
    void namesAndStructures() {
        assertEquals(Crystal.JADE, Crystal.byName("Jade Crystal").orElseThrow());
        assertEquals(Crystal.AMETHYST, Crystal.byName("amethyst").orElseThrow());
        assertEquals(Crystal.TOPAZ, Crystal.byStructure("Khazad-dum").orElseThrow());
        for (Crystal c : Crystal.values()) assertEquals(c, Crystal.byStructure(c.structure).orElseThrow());
        assertTrue(Crystal.byName("Ruby").isEmpty());
        assertTrue(Crystal.byStructure("Jungle").isEmpty());
    }
}
