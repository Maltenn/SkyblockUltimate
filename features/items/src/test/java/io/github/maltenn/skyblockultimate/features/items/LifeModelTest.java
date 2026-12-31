package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LifeModelTest {
    private static final LifeModel PLAYER = new LifeModel(1000, 500, 0, 0);

    @Test
    void healthTimesDefense() {
        assertEquals(6000, PLAYER.effective(), 1e-9);
        assertEquals(10, PLAYER.gain(Map.of("health", 100.0)), 1e-9);
        assertEquals(10, PLAYER.gain(Map.of("defense", 60.0)), 1e-9);
        // They multiply.
        assertEquals(21, PLAYER.gain(Map.of("health", 100.0, "defense", 60.0)), 1e-9);
        assertEquals(10, PLAYER.gain(Map.of("ward", 60.0)), 1e-9);
        assertEquals(0, PLAYER.gain(Map.of("strength", 500.0, "true_defense", 50.0)), 1e-9);
    }

    @Test
    void whatAPetGaveGoesAwayAgain() {
        for (var perk : List.of(Map.of("health_percent", 20.0), Map.of("defense_percent", 30.0), Map.of("bulk", .05), Map.of("fortress", .1),
                Map.of("less", 30.0))) {
            var with = PLAYER.with(perk);
            assertTrue(with.effective() > PLAYER.effective(), perk.toString());
            var gone = with.with(Map.of(perk.keySet().iterator().next(), -perk.values().iterator().next()));
            assertEquals(PLAYER.effective(), gone.effective(), 1e-6, perk.toString());
        }
    }

    @Test
    void lessDamageTakenIsMoreHealth() {
        assertEquals(100 / .7 - 100, PLAYER.gain(Map.of("less", 30.0)), 1e-9);
        assertTrue(Double.isFinite(PLAYER.gain(Map.of("less", 500.0))));
    }

    @Test
    void oneMoreDefenseIsWorthLessTheMoreThereIs() {
        double low = new LifeModel(1000, 100, 0, 0).gain(Map.of("defense", 10.0));
        double high = new LifeModel(1000, 1000, 0, 0).gain(Map.of("defense", 10.0));
        assertTrue(low > 5 * high, low + " " + high);
    }
}
