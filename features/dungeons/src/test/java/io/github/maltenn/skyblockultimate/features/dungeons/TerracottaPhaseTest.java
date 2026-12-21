package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class TerracottaPhaseTest {
    private static final String AIR = "minecraft:air", POT = "minecraft:flower_pot";
    private static final Vec3 A = new Vec3(0, 0, 0), B = new Vec3(1, 0, 0);
    private final TerracottaPhase phase = new TerracottaPhase();

    @Test
    void floorsAndExactDeadlines() {
        assertFalse(phase.begin("Bonzo", "F6"));
        assertFalse(phase.begin("Sadan", "F7"));
        for (String floor : List.of("F6", "M6", "")) {
            int duration = floor.equals("M6") ? 240 : 300;
            assertTrue(phase.begin("Sadan", floor));
            phase.configure(300, 240);
            phase.change(new BlockChanged(AIR, POT, A, 0), 5);
            assertFalse(phase.begin("Sadan", floor));
            phase.change(new BlockChanged(AIR, POT, A, 0), 10);
            phase.change(new BlockChanged(POT, "minecraft:potted_poppy", A, 0), 20);
            assertEquals(1, phase.waiting());
            assertFalse(phase.expireNext(duration + 4.99));
            assertTrue(phase.expireNext(duration + 5));
            assertFalse(phase.expireNext(duration + 5));
            assertEquals(1, phase.respawns());
            phase.reset();
            assertEquals(0, phase.respawns());
        }
    }

    @Test
    void earlyRemovalOrderingAndReset() {
        var spawn = new BlockChanged(AIR, POT, A, 0);
        phase.change(spawn, 0);
        assertEquals(0, phase.waiting());
        phase.begin("Sadan", "M6");
        phase.configure(300, 240);
        phase.change(spawn, 30);
        phase.change(new BlockChanged(AIR, POT, B, 0), 20);
        assertEquals(B, phase.pot(0).position());
        phase.change(new BlockChanged(POT, AIR, B, 0), 25);
        assertEquals(A, phase.pot(0).position());
        assertFalse(phase.expireNext(260));
        phase.reset();
        assertEquals(0, phase.waiting());
        assertFalse(phase.active());
    }
}
