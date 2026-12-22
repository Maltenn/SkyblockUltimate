package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShaftStateTest {
    @Test
    void roundTripAndRejectOtherServersAndBrokenFields() {
        var exit = ShaftEntrance.exit(new Vec3(-2.5, 44, 8), -90);
        var state = new ShaftState("m1", exit, ShaftEntrance.ladderGuess(exit),
                List.of(new ShaftCorpses.Saved(new ShaftCorpses.Spot(CorpseType.UMBER, exit.position()), true, true)), true);
        String text = state.encode();
        assertEquals(Optional.of(state), ShaftState.restore(text, "m1"));
        assertTrue(ShaftState.restore(text, "m2").isEmpty());
        for (var bad : List.of("", "broken", text.replace("true", "maybe"), text.replace("-2.5", "NaN"),
                text.replace("UMBER", "UNKNOWN"), text.replace("EAST", "bad"), text.replace("@", ""))) {
            assertTrue(ShaftState.restore(bad, "m1").isEmpty(), bad);
        }
    }

    @Test
    void boundedEvenWithNoExit() {
        var rows = new ArrayList<ShaftCorpses.Saved>();
        for (int i = 0; i < 10; i++) {
            rows.add(new ShaftCorpses.Saved(new ShaftCorpses.Spot(CorpseType.LAPIS, new Vec3(i, 0, 1)), true, false));
        }
        var state = new ShaftState("m1", null, null, rows, false);
        assertEquals(rows.subList(0, 8), ShaftState.restore(state.encode(), "m1").orElseThrow().corpses());
    }
}
