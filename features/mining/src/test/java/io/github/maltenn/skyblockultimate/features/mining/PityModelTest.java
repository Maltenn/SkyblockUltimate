package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.mining.PityLine.Reading;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PityModelTest {
    private final PityModel model = new PityModel();

    @Test
    void estimatesFollowWeightsDirectionAndProfileRestore() {
        model.weights(PityModel.parseWeights("ore=2"));
        model.restore(20, 100, 0, "up");
        assertEquals(40L, model.snapshot(0).blocksLeft().get("Ore"));
        model.weights(PityModel.parseWeights("ore=4"));
        assertEquals(20L, model.snapshot(1).blocksLeft().get("Ore"));
        model.direction("remaining");
        assertEquals(5L, model.snapshot(2).blocksLeft().get("Ore"));
        model.restore(60, 100, 3, "down");
        assertEquals(10L, model.snapshot(3).blocksLeft().get("Ore"));
    }

    @Test
    void blocksAndPerks() {
        model.reading(new Reading(1340, 2000), 0);
        var s = model.snapshot(0);
        assertEquals(67, s.percent());
        assertEquals(660, s.remaining());
        assertEquals(Map.of("Tunnel Gemstone", 66L, "Titanium", 83L, "Gemstone", 83L, "Tungsten", 165L,
                "Umber", 165L, "Glacite", 165L, "Mithril", 330L), s.blocksLeft());
        assertTrue(s.partial());
        model.surveyor(0);
        model.core(8);
        assertFalse(model.snapshot(0).partial());
        assertEquals(660, model.snapshot(0).chancePerBlock());
        model.surveyor(20);
        assertEquals(573.9, model.snapshot(0).chancePerBlock());
        model.core(9);
        assertEquals(528, model.snapshot(0).chancePerBlock());
        model.weights(PityModel.parseWeights("ore=7, broken, x=0, b=-1, c=?"));
        assertEquals(Map.of("Ore", 95L), model.snapshot(0).blocksLeft());
        model.weights(PityModel.parseWeights(""));
        assertEquals(s.blocksLeft(), model.snapshot(0).blocksLeft());
    }

    @Test
    void learnsDownAndResets() {
        model.reading(new Reading(500, 1000), 0);
        model.reading(new Reading(400, 1000), 9999);
        assertEquals("unknown", model.snapshot(9999).direction());
        model.reading(new Reading(390, 1000), 10000);
        assertEquals("down", model.snapshot(10000).direction());
        assertEquals(610, model.spawned(10000).orElseThrow());
        assertEquals(0, model.snapshot(10000).progress());
        assertEquals(1000, model.snapshot(10000).remaining());
        model.staleMinutes(1);
        model.reading(new Reading(999, 1000), 11000);
        assertTrue(model.snapshot(71001).stale());
        assertTrue(model.spawned(71001).isEmpty());
    }

    @Test
    void paceExcludesIdleIntervalsAndExpires() {
        model.reading(new Reading(0, 1000), 0);
        model.reading(new Reading(59, 1000), 59000);
        assertEquals("up", model.snapshot(59000).direction());
        assertTrue(model.snapshot(59000).etaSeconds().isEmpty());
        model.reading(new Reading(60, 1000), 60000);
        assertEquals(940, model.snapshot(60000).etaSeconds().orElseThrow());
        model.reading(new Reading(70, 1000), 300000);
        model.reading(new Reading(130, 1000), 360000);
        assertEquals(60, model.snapshot(360000).perMinute());
        assertEquals(870, model.snapshot(360000).etaSeconds().orElseThrow());
        assertTrue(model.snapshot(1000000).etaSeconds().isEmpty());
    }
}
