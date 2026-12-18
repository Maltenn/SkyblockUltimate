package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TeleportPadsTest {
    @Test
    void centroidIgnoresAnOutlierAndFeetHaveTolerance() {
        var a = new Pad(-1, 70, 0);
        var b = new Pad(1, 70, 0);
        var pads = new HashSet<>(Set.of(a, b));
        assertTrue(TeleportPads.read(pads).reading());
        for (int k = -3; k <= 3; k++) {
            for (int edge : List.of(-10, 10)) {
                pads.add(new Pad(k * 2, 70, edge));
                pads.add(new Pad(edge, 70, k * 2));
            }
        }
        pads.add(new Pad(60, 70, 0));
        var layout = TeleportPads.read(pads);
        assertEquals(30, layout.pads().size());
        assertEquals(Set.of(a, b), layout.centre());
        var feet = new Vec3(-.5, 70.81, .5);
        assertEquals(a, layout.under(feet).orElseThrow());
        assertEquals(a, layout.under(feet.add(-.9, 0, 0)).orElseThrow());
        assertTrue(layout.under(feet.add(-1.2, 0, 0)).isEmpty());
        assertTrue(layout.under(feet.add(0, 1, 0)).isEmpty());
        assertEquals(a, layout.near(feet.add(-1.2, 0, 0), 1.5).orElseThrow());
    }
}
