package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.mining.WeightInputs.Reading;
import io.github.maltenn.skyblockultimate.features.mining.WeightInputs.State;
import java.util.Map;

class WeightMathTest {
    @Test
    void workedProfile() {
        var inputs = new WeightInputs();
        Map.of("xp", 79313598, "MITHRIL_ORE", 2600000, "GEMSTONE_COLLECTION", 10100000,
                "HARD_STONE", 29600000, "scatha", 120, "worm", 300, "nucleus", 50)
                .forEach((id, n) -> inputs.put(id, new Reading(n, State.KNOWN, 1)));
        inputs.powder("mithril", true, 6011, 1);
        inputs.powder("mithril", false, 12000000, 1);
        inputs.powder("gemstone", true, 308777, 1);
        inputs.powder("gemstone", false, 20000000, 1);
        inputs.powder("glacite", true, 3766, 1);
        inputs.powder("glacite", false, 2000000, 1);
        var expected = Map.of("xp", 3305, "mithril", 1716, "gemstone", 2902, "glacite", 287,
                "MITHRIL_ORE", 743, "GEMSTONE_COLLECTION", 697, "HARD_STONE", 1480,
                "scatha", 1500, "worm", 2500, "nucleus", 1250);
        var costs = WeightCosts.DEFAULT;
        for (var row : costs.rows()) {
            assertEquals(expected.getOrDefault(row.id(), 0).longValue(),
                    WeightMath.part(inputs.get(row.id()).amount(), row.cost()), row.id());
        }
        var core = WeightMath.score(inputs, costs, false, false);
        assertEquals(11130, core.total());
        assertFalse(core.complete());
        assertTrue(core.missing().contains("Gold"));
        assertEquals(16380, WeightMath.score(inputs, costs, true, false).total());
        inputs.put("SULPHUR", new Reading(1, State.KNOWN, 2));
        assertEquals(11131, WeightMath.score(inputs, costs, false, false).total());
        assertEquals(11230, WeightMath.score(inputs, costs.override("SULPHUR=1"), false, false).total());
        assertEquals(5000, WeightMath.part(120000000, 2400000));
        for (String bad : new String[]{"xp=0", "xp=text", "SULPHUR_ORE=500"}) {
            assertTrue(assertThrows(IllegalArgumentException.class, () -> costs.override(bad))
                    .getMessage().contains(bad.split("=")[0]));
        }
    }
}
