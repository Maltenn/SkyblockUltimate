package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RevenantPatternsTest {
    @Test
    void containsLiteralChargeTag() {
        var pattern = RevenantPatterns.BOOM.compiled();
        assertTrue(pattern.matcher("Boom!").matches());
        assertTrue(pattern.matcher("§c☠ Boom! §r").find());
        assertFalse(pattern.matcher("Superboom TNT").find());
        assertFalse(pattern.matcher("Boomer").find());
        assertFalse(pattern.matcher("Atoned Horror").find());
    }
}
