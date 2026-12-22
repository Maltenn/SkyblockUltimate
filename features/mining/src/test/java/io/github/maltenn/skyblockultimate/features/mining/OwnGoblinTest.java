package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.CommissionTargetsTest.mob;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class OwnGoblinTest {
    private final OwnGoblin own = new OwnGoblin();
    private final Vec3 player = new Vec3(0, 70, 0);
    private final Mob gold = mob(1, "Golden Goblin", false, false, true);

    @Test
    void smallerReadDropsOldIdsAndSameNameDoesNotFixIdentity() {
        var old = mob(300, gold.name(), false, false, true);
        own.read(List.of(gold, old), player, 0);
        own.read(List.of(gold), player, 100);
        own.spawned("Golden", 200);
        assertEquals(300, own.read(List.of(gold, old), player, 300).orElseThrow());
        own.spawned("Diamond", 400);
        assertTrue(own.read(List.of(mob(400, gold.name(), false, false, true)), player, 500).isEmpty());
    }

    @Test
    void nearestNewOfRightKind() {
        own.read(List.of(gold), player, 0);
        own.spawned("Golden", 100);
        assertTrue(own.read(List.of(gold), player, 200).isEmpty());
        var near = mob(3, gold.name(), false, false, true);
        var far = mob(5, gold.name(), false, false, true);
        assertEquals(3, own.read(List.of(gold, near, far), player, 300).orElseThrow());
        assertTrue(own.read(List.of(near), player, 400).isEmpty());
    }

    @Test
    void diamondAndCountdown() {
        own.spawned("Diamond", 1000);
        assertTrue(own.read(List.of(gold), player, 1200).isEmpty());
        var diamond = mob(7, "Diamond Goblin", false, false, true);
        assertEquals(7, own.read(List.of(diamond), player, 2000).orElseThrow());
        assertEquals(24, own.secondsLeft(7000));
        assertEquals("despawned", own.gone(player, 31000));
    }

    @Test
    void fallbackOnlyInRange() {
        own.read(List.of(gold), player, 0);
        own.spawned("Golden", 0);
        own.read(List.of(gold), player, 9000);
        assertEquals(1, own.timeout(player, 10000).orElseThrow());
        own.spawned("Golden", 12000);
        assertTrue(own.read(List.of(gold), player.add(14, 0, 0), 22000).isEmpty());
        assertFalse(own.watching());
        assertTrue(own.read(List.of(gold), player, 23000).isEmpty());
    }

    @Test
    void firstArrivalAfterWindowDoesNotBecomeFallback() {
        own.spawned("Golden", 0);
        assertTrue(own.read(List.of(gold), player, 10001).isEmpty());
        assertFalse(own.watching());
    }

    @Test
    void twoMissesAndDistance() {
        own.spawned("Golden", 0);
        own.read(List.of(gold), player, 500);
        own.read(List.of(), player, 1000);
        assertEquals("", own.gone(player, 1000));
        own.read(List.of(), player, 1200);
        assertEquals("killed", own.gone(player, 1200));
        assertEquals("lost", own.gone(player.add(8, 0, 0), 1200));
    }
}
