package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.combat.Sighting.Edge;
import io.github.maltenn.skyblockultimate.features.combat.Sighting.Owner;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SightingTest {
    private final Sighting book = new Sighting();
    private final Vec3 feet = point(0);

    private static Vec3 point(int x) {
        return new Vec3(x, 70, 0);
    }

    private Mob mob(int id, int x) {
        return new Mob(id, "Vanquisher", OptionalInt.empty(), OptionalLong.of(5000), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(), point(x), Optional.empty());
    }

    @Test
    void nearestClaimOnceAndDeath() {
        book.spawnLine(feet, 0);
        book.spawnLine(point(10), 300);
        var changes = book.seen(List.of(mob(1, 9), mob(2, -12), mob(3, 10)), 500);
        assertEquals(List.of(Owner.YOURS, Owner.YOURS, Owner.NEARBY),
                changes.stream().map(c -> c.tracked().owner()).toList());
        assertTrue(book.seen(List.of(mob(1, 30)), 1000).isEmpty());
        var death = book.died(1, 3700).orElseThrow();
        assertEquals(Edge.KILLED, death.edge());
        assertEquals(point(30), death.tracked().position());
        assertEquals(3, death.seconds());
        assertTrue(book.died(1, 3800).isEmpty());
    }

    @Test
    void soundOnlyRefinesRecentLocalClaim() {
        book.sound(point(20), feet, 0);
        assertFalse(book.claiming());
        book.spawnLine(feet, 1);
        book.sound(point(20), feet, 2500);
        book.sound(point(50), feet, 2600);
        book.sound(feet, feet, 4000);
        assertEquals(Owner.YOURS, book.seen(List.of(mob(1, 30)), 4100).getFirst().tracked().owner());
        book.spawnLine(feet, 5000);
        assertEquals(Owner.NEARBY, book.seen(List.of(mob(2, 30)), 5100).getFirst().tracked().owner());
        var expired = book.seen(List.of(mob(3, 1)), 15001);
        assertEquals(Edge.SPAWNED_UNSEEN, expired.getFirst().edge());
        assertTrue(expired.getFirst().approximate());
        assertEquals(feet, expired.getFirst().tracked().position());
        assertEquals(Owner.NEARBY, expired.getLast().tracked().owner());
        assertTrue(book.absent(feet, 15002).isEmpty());
    }

    @Test
    void lossAndForgetting() {
        book.seen(List.of(mob(1, 2), mob(2, 80)), 0);
        assertTrue(book.absent(feet, 14999).isEmpty());
        assertEquals(Edge.GONE, book.absent(feet, 15000).getFirst().edge());
        assertNull(book.tracked(1));
        assertNotNull(book.tracked(2));
        assertTrue(book.absent(feet, 300000).isEmpty());
        assertNull(book.tracked(2));
    }

    @Test
    void sharingPriorityAndReset() {
        book.spawnLine(feet, 0);
        book.seen(List.of(mob(1, 5)), 100);
        book.spawnLine(point(70), 500);
        book.absent(feet, 10500);
        book.seen(List.of(mob(2, 10), mob(3, 3)), 11000);
        assertEquals(1, book.shareTarget(11000, true).orElseThrow().tracked().id());
        book.died(1, 12000);
        assertTrue(book.shareTarget(12000, false).orElseThrow().approximate());
        assertTrue(book.shareTarget(70500, false).isEmpty());
        assertEquals(3, book.shareTarget(70500, true).orElseThrow().tracked().id());
        assertTrue(book.shareTarget(71000, true).isEmpty());
        book.spawnLine(feet, 72000);
        book.reset();
        assertFalse(book.claiming());
        assertNull(book.tracked(2));
    }
}
