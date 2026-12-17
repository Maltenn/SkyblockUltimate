package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SpeedModelTest {
    @Test
    void walking() {
        // 2000 / 4.317 = 463.28. Divide by reachable rows and round up.
        assertEquals(4.317, SpeedModel.blocksPerSecond(100), .0001);
        assertEquals(93, SpeedModel.speedFor(5));
        assertEquals(155, SpeedModel.speedFor(3));
        assertEquals(328, SpeedModel.speedFor(Math.sqrt(2)));
        assertEquals(232, SpeedModel.speedFor(2));
        assertEquals(464, SpeedModel.speedFor(1));
        assertEquals(500, SpeedModel.speedFor(.9));
    }

    @Test
    void tuneOnlySustainedPlausibleRuns() {
        // 155 * 20 / 17 = 182.35
        assertEquals(182, SpeedModel.tuned(155, 17, 30).orElseThrow());
        assertTrue(SpeedModel.tuned(155, 19.6, 30).isEmpty());
        assertTrue(SpeedModel.tuned(155, 8, 30).isEmpty());
        assertTrue(SpeedModel.tuned(155, 17, 15).isEmpty());
        assertEquals(500, SpeedModel.tuned(464, 10, 20).orElseThrow());
    }

    @Test
    void everyToolHasALayout() {
        var names = new java.util.HashSet<String>();
        FarmingRate.TOOLS.values().forEach(c -> names.add(c.name()));
        names.add("Moonflower"); // Same tool as Sunflower after dark.
        assertEquals(names, FarmGuide.LAYOUTS.keySet());
        names.forEach(name -> assertTrue(SpeedModel.defaultLayout(name).blocksPerStep() > 0));
    }
}
