package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BloodfiendFight.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class BloodfiendFightTest {
    private final BloodfiendFight fight = new BloodfiendFight();
    private int id = 1;
    private long now;

    private Snapshot read(boolean twin, boolean mania, Boolean green, boolean steak) {
        return fight.update(new Sample(now, id, OptionalLong.of(400), OptionalLong.empty(), 3, twin,
                twin ? OptionalDouble.of(1.2) : OptionalDouble.empty(), mania, OptionalDouble.empty(),
                Optional.ofNullable(green), steak));
    }

    @Test
    void priorityAndSteakEdges() {
        var damage = read(false, false, null, false);
        assertEquals(Phase.DAMAGE, damage.phase());
        assertEquals(40, damage.steakHp().orElseThrow());
        var steak = read(false, false, null, true);
        assertEquals(Phase.STEAK, steak.phase());
        assertEquals(0, steak.steakHp().orElseThrow());
        assertEquals(List.of(new SteakReady(400, 1800)), steak.events());
        assertTrue(read(false, false, null, true).events().isEmpty());
        assertEquals(Phase.TWINCLAWS, read(true, false, null, true).phase());
        assertEquals(Phase.MANIA, read(true, true, true, true).phase());
        read(false, true, true, false);
        assertEquals(steak.events(), read(false, true, true, true).events());
    }

    @Test
    void twinEdgesAndClock() {
        var start = read(true, false, null, false);
        assertInstanceOf(TwinclawsStarted.class, start.events().getFirst());
        assertEquals(.8, fight.at(400).twinSeconds().orElseThrow());
        assertEquals(0, fight.at(2000).twinSeconds().orElseThrow());
        assertTrue(read(true, false, null, false).events().isEmpty());
        read(false, false, null, false);
        assertEquals(start.events(), read(true, false, null, false).events());
        id++;
        assertEquals(start.events(), read(true, false, null, false).events());
    }

    @Test
    void floorEdgesAndTwoMisses() {
        assertInstanceOf(ManiaStarted.class, read(false, true, true, false).events().getFirst());
        assertTrue(read(false, true, null, false).events().isEmpty());
        assertTrue(read(false, true, false, false).events().isEmpty());
        read(false, true, true, false);
        assertEquals(List.of(new LeftRing()), read(false, true, false, false).events());
        assertEquals(Phase.MANIA, read(false, false, false, false).phase());
        now = 4000;
        assertEquals(List.of(new ManiaEnded(4)), read(false, false, false, false).events());
        read(false, false, true, false);
        assertTrue(read(false, false, false, false).events().isEmpty());
    }
}
