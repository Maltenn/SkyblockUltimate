package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PoisonCheckTest {
    @Test
    void missingAndLowAreDistinctEvenWithoutArrowData() {
        var missing = PoisonCheck.check(Map.of(), Optional.empty(), 32, 256);
        assertEquals("missing", missing.state());
        assertEquals("danger", missing.level());
        var low = PoisonCheck.check(Map.of("TOXIC_ARROW_POISON", 12L), Optional.empty(), 32, 256);
        assertEquals("low", low.state());
        assertEquals("warning", low.level());
        assertFalse(low.arrowsLow());
    }

    @Test
    void mixedStacksCoverPoisonButArrowsAreIndependent() {
        var mix = Map.of("TOXIC_ARROW_POISON", 20L, "TWILIGHT_ARROW_POISON", 20L);
        var ready = PoisonCheck.check(mix, Optional.empty(), 32, 256);
        assertEquals(40, ready.total());
        assertEquals("ok", ready.level());
        var shortfall = PoisonCheck.check(mix, Optional.of(100L), 32, 256);
        assertTrue(shortfall.arrowsLow());
        assertEquals("ok", shortfall.state());
        assertEquals("warning", shortfall.level());
        assertEquals("ok", PoisonCheck.check(mix, Optional.of(256L), 40, 256).level());
    }

    @Test
    void zeroMinimumStillWarnsOnEmpty() {
        assertEquals("missing", PoisonCheck.check(Map.of(), Optional.empty(), 0, 0).state());
        assertEquals("ok", PoisonCheck.check(Map.of("TWILIGHT_ARROW_POISON", 1L),
                Optional.of(0L), 0, 0).level());
    }
}
