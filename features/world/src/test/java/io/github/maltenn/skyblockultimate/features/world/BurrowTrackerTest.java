package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.BurrowParticles.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Random;
import org.junit.jupiter.api.Test;

class BurrowTrackerTest {
    private final BurrowTracker tracker = new BurrowTracker();
    private final Vec3 top = new Vec3(-2.5, 70, .5);
    private final Random random = new Random(405);

    private void puff(String type, Vec3 point, long time) {
        int count = type.equals(ENCHANT) ? 5 : random.nextInt(2, 5);
        for (int i = 0; i < count; i++) {
            Vec3 p = point.add(random.nextDouble() - .5, random.nextDouble() * (type.equals(ENCHANT) ? .4 : .1),
                    random.nextDouble() - .5);
            tracker.particle(type, p, top, time);
        }
    }

    private void pair(Vec3 point, long now) {
        puff(ENCHANT, point, now);
        puff(ENCHANT, point, now + 500);
    }

    @Test
    void confirmsRepeatingCloudsAndLocatesEachKind() {
        for (String type : new String[]{START, MOB, TREASURE}) {
            tracker.reset();
            puff(ENCHANT, top, 0);
            puff(type, top, 0);
            assertTrue(tracker.burrows().isEmpty());
            puff(ENCHANT, top, 500);
            assertEquals(BurrowKind.UNKNOWN, tracker.burrows().getFirst().kind());
            puff(type, top, 500);
            var b = tracker.burrows().getFirst();
            assertEquals(BurrowParticles.kind(type), b.kind());
            assertEquals(-3, b.x());
            assertEquals(69, b.y());
            assertEquals(0, b.z());
            assertEquals(top, b.centre());
        }
    }

    @Test
    void rejectsNoise() {
        pair(top.add(42, 0, 0), 0);
        puff(MOB, top, 0);
        puff(MOB, top, 500);
        puff(ENCHANT, top, 600);
        puff(ENCHANT, top, 1099);
        assertTrue(tracker.burrows().isEmpty());
        tracker.reset();
        for (int i = 0; i < 30; i++) tracker.particle(ENCHANT, top, top, i * 200L);
        assertTrue(tracker.burrows().isEmpty());
    }

    @Test
    void combatNeedsThreePuffsLeadToRetype() {
        pair(top, 0);
        puff(TREASURE, top, 500);
        puff(TREASURE, top, 1000);
        for (int i = 0; i < 4; i++) {
            puff(MOB, top.add(3, 0, 0), 1200 + i * 200);
            puff(MOB, top, 1200 + i * 200);
        }
        assertEquals(BurrowKind.TREASURE, tracker.burrows().getFirst().kind());
        puff(MOB, top, 2000);
        assertEquals(BurrowKind.MOB, tracker.burrows().getFirst().kind());
    }

    @Test
    void nearbyBlocksDigSmokeAndCooldown() {
        pair(top, 0);
        pair(top.add(3, 0, 0), 0);
        assertEquals(2, tracker.burrows().size());
        assertNull(tracker.dug(top.add(-4.1, 0, 0), 600));
        var hit = tracker.dug(top.add(2, 0, 0), 600);
        assertEquals("dug", hit.reason());
        assertEquals(0, hit.burrow().x());
        assertNull(tracker.smoke(top.add(2, 0, 0), 600));
        assertEquals("smoke", tracker.smoke(top, 600).reason());
        pair(top, 800);
        assertTrue(tracker.burrows().isEmpty());
        puff(ENCHANT, top, 2599);
        puff(ENCHANT, top, 2600);
        assertTrue(tracker.burrows().isEmpty());
        puff(ENCHANT, top, 3100);
        assertEquals(1, tracker.burrows().size());
        tracker.reset();
        assertTrue(tracker.burrows().isEmpty());
    }

    @Test
    void silenceOnlyCountsWithSpadeNearby() {
        pair(top, 0);
        assertTrue(tracker.expire(top, 0, 4499).isEmpty());
        assertTrue(tracker.expire(top, -1, 5000).isEmpty());
        assertTrue(tracker.expire(top, 5000, 7999).isEmpty());
        assertTrue(tracker.expire(top.add(29, 0, 0), 5000, 8000).isEmpty());
        assertTrue(tracker.expire(top, 5000, 8100).isEmpty(), "just back in range");
        assertTrue(tracker.expire(top, 5000, 11099).isEmpty());
        assertEquals("gone", tracker.expire(top, 5000, 11100).getFirst().reason());
    }

    @Test
    void anotherLobbyKeepsFindsAndForgetsHalfSeenOnes() {
        pair(top, 0);
        puff(ENCHANT, top.add(8, 0, 0), 600);
        assertTrue(tracker.expire(top, 600, 600).isEmpty());
        tracker.leave();
        puff(ENCHANT, top.add(8, 0, 0), 1200);
        assertEquals(1, tracker.burrows().size());
        // The next lobby shows it again, or it goes after three seconds beside it.
        assertTrue(tracker.expire(top, 60_000, 63_000).isEmpty());
        assertEquals("gone", tracker.expire(top, 60_000, 66_000).getFirst().reason());
        pair(top, 70_000);
        tracker.leave();
        assertEquals("gone", tracker.expire(top.add(300, 0, 0), -1, 70_500 + BurrowTracker.KEEP).getFirst().reason());
    }

    @Test
    void theSameBurrowInTheNextLobbyIsNoNewFind() {
        pair(top, 0);
        var found = tracker.burrows().getFirst();
        tracker.leave();
        // The first particles there can lean over the edge of the block.
        for (int i = 0; i < 12; i++) {
            Vec3 p = top.add(.52 + (i % 2 == 0 ? .2 : -.2), .1, i % 4 < 2 ? .2 : -.2);
            assertNull(tracker.particle(ENCHANT, p, top, 60_000 + i * 60L));
        }
        assertEquals(1, tracker.burrows().size());
        assertEquals(found.id(), tracker.burrows().getFirst().id());
        assertEquals(found.x(), tracker.burrows().getFirst().x());
    }

    @Test
    void displacingSampleWindowKeepsConfirmedMarkersAndIds() {
        pair(top, 0);
        var original = tracker.burrows().getFirst();
        for (int i = 1; i <= 64; i++) pair(top.add(i % 9 * 3, 0, i / 9 * 3), 600 + i);
        assertEquals(65, tracker.burrows().size());
        pair(top, 2000);
        assertEquals(65, tracker.burrows().size());
        assertEquals(original.id(), tracker.dug(top, 2600).burrow().id());
        assertEquals("smoke", tracker.smoke(top.add(3, 0, 0), 2700).reason());
        assertEquals(63, tracker.burrows().size());
    }

    @Test
    void evictsOldestAndStaleCandidates() {
        puff(ENCHANT, top, 0);
        for (int i = 1; i <= 64; i++) puff(ENCHANT, top.add(i % 9 * 3, 0, i / 9 * 3), i);
        puff(ENCHANT, top, 500);
        puff(ENCHANT, top, 5500);
        assertTrue(tracker.burrows().isEmpty());
    }
}
