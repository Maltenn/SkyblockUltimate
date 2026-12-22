package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrateSpot.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class PreWatchTest {
    private final PreWatch run = new PreWatch();
    private final Vec3 far = new Vec3(0, 70, 0);

    private void scan(long time, Vec3 player, CrateSpot... piles) {
        run.scan(time, player, Arrays.stream(piles).map(s -> new BlockSeen("minecraft:chest",
                s.pickup, BlockSeen.Holder.CARRIED, OptionalInt.of(1))).toList(), List.of());
    }

    @Test
    void registrationAndLateArrival() {
        for (var spot : List.of(TRIANGLE, X, EQUALS, SLASH)) {
            var watch = new PreWatch();
            watch.platform(spot.pickup.add(spot.preRadius + .01, 0, 0));
            assertNull(watch.pre());
            watch.scan(1, spot.pickup, List.of(), List.of());
            assertTrue(watch.late());
            assertEquals(spot, watch.pre());
            watch = new PreWatch();
            watch.platform(spot.pickup.add(spot.preRadius, 30, 0));
            assertEquals(spot, watch.pre());
            assertFalse(watch.late());
        }
        run.platform(far);
        run.fall(0);
        scan(1, TRIANGLE.pickup);
        assertNull(run.pre());
        run.configure(X, false, true, true);
        assertEquals(X, run.pre());
        assertTrue(run.manual());
    }

    @Test
    void assignmentAndVisibility() {
        assertEquals(X_CANNON, nearest(X.pickup.add(0, 60, 14), false));
        assertEquals(X, nearest(X.pickup.add(0, 0, 12), false));
        assertNull(nearest(far, false));
        run.fall(0);
        scan(1, SHOP.pickup.add(0, 0, -40));
        scan(2, far);
        run.fall(2999);
        run.advance(3000);
        assertEquals(Map.of(SHOP, "seen"), run.missing());
    }

    @Test
    void sixButNotFiveAndPresenceBeatsCalls() {
        run.call(SHOP);
        run.fall(0);
        scan(1, far, SHOP, TRIANGLE, X, EQUALS, SLASH);
        run.call(X);
        assertTrue(run.missing().isEmpty());
        scan(2, far, SQUARE);
        run.advance(3000);
        assertEquals(Map.of(X_CANNON, "inferred"), run.missing());
        run.call(X_CANNON);
        assertEquals("inferred", run.missing().get(X_CANNON));
        var five = new PreWatch();
        five.fall(0);
        five.scan(1, far, Arrays.stream(values()).limit(5).map(s -> new BlockSeen("minecraft:player_head",
                s.pickup, BlockSeen.Holder.CARRIED, OptionalInt.empty())).toList(), List.of());
        five.advance(3000);
        assertTrue(five.missing().isEmpty());
    }

    @Test
    void multipleMissingAndBlockedAlternatives() {
        run.platform(TRIANGLE.pickup);
        run.call(SHOP);
        assertNull(run.advice());
        run.fall(0);
        assertEquals(X_CANNON, run.advice().pickup());
        run.call(X_CANNON);
        assertEquals(List.of(SHOP, X_CANNON), List.copyOf(run.missing().keySet()));
        assertNull(run.advice());
        run.call(SLASH);
        assertEquals(SQUARE, run.advice().pickup());
        run.end();
        assertEquals("ended", run.done());
        assertNull(run.advice());
        assertNull(run.pre());
        assertTrue(run.missing().isEmpty());
    }

    @Test
    void ownDeliveryAndFilledDrop() {
        run.platform(X.pickup);
        run.fall(0);
        run.call(X);
        run.delivered();
        assertEquals(2, run.step());
        assertEquals(SHOP, run.advice().pickup());
        run.scan(1, far, List.of(), List.of(new NameTag(1, "✓ SUPPLIES RECEIVED ✓",
                SHOP.drop.orElseThrow().add(2.5, 9, 0))));
        assertEquals("filled", run.done());
        assertNull(run.advice());
    }

    @Test
    void goEndsOnDelivery() {
        run.platform(X.pickup);
        run.fall(0);
        run.call(SHOP);
        run.delivered();
        assertEquals("delivered", run.done());
        run.call(TRIANGLE);
        assertNull(run.advice());
    }

    @Test
    void continuousAbsenceAfterSighting() {
        run.platform(TRIANGLE.pickup);
        run.fall(0);
        scan(0, TRIANGLE.pickup, TRIANGLE, X_CANNON);
        scan(3000, far);
        assertEquals(Set.of(EQUALS, SHOP), run.missing().keySet());
        scan(4000, far, X_CANNON);
        scan(5000, far);
        run.advance(6999);
        assertNotNull(run.advice());
        run.advance(7000);
        assertNull(run.advice());
        assertEquals("taken", run.done());
    }
}
