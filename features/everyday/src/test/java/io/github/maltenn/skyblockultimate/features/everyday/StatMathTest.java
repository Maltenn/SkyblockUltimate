package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StatMathTest {
    @Test
    void absorptionUsesHeartRatioAndRejectsGhosts() {
        var hurt = Optional.of(new PlayerVitals(18, 20, 4, 300, 300, false));
        assertEquals(300, StatMath.absorption(1605, 1305, Optional.empty()));
        assertEquals(0, StatMath.absorption(900, 1000, hurt));
        assertEquals(200, StatMath.absorption(1100, 1000, hurt));
        assertEquals(50, StatMath.absorption(950, 1000, hurt));
        assertEquals(0, StatMath.absorption(950, 1000, Optional.of(new PlayerVitals(18, 20, 0, 0, 300, true))));
        assertEquals(1000, StatMath.absorption(3000, 1000, hurt));
    }

    @Test
    void airAndInvalidVitals() {
        assertEquals(95, StatMath.airTenths(190));
        assertEquals(96, StatMath.airTenths(191));
        assertEquals(0, new PlayerVitals(20, 20, 0, -10, 300, true).air());
        assertEquals(300, new PlayerVitals(20, 20, 0, 301, 300, false).air());
        assertThrows(IllegalArgumentException.class, () -> new PlayerVitals(Float.NaN, 20, 0, 0, 300, true));
    }
}
