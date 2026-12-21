package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class FarmLaneWalkTest {
    private final FarmLaneBook book = new FarmLaneBook();
    private FarmLaneWalk walk = new FarmLaneWalk();
    private long time;

    private FarmLaneWalk.Sample step(double x) {
        return walk.sample(book, "wheat", new Vec3(x, 70, 80), time += 200, 1, 10, 3);
    }

    @Test
    void turnThresholdAndSpeed() {
        assertNull(step(0).view().heading());
        for (int i = 1; i <= 10; i++) step(i);
        assertEquals(5, walk.speed());
        assertNull(step(8.51).end());
        var turn = step(8.5);
        assertEquals(10, turn.end().feet().x());
        assertEquals("west", turn.view().heading());
        for (int i = 0; i < 12; i++) assertEquals("west", step(8.5).view().heading());
        assertEquals(0, walk.speed());
    }

    @Test
    void zTravelAndBreakMinimum() {
        for (int i = 0; i <= 3; i++) {
            var sample = walk.sample(book, "wheat", new Vec3(2, 70, 80 - i * 4), time += 200, 1, 10, 3);
            if (i > 0) assertEquals("north", sample.view().heading());
        }
        var turn = walk.sample(book, "wheat", new Vec3(2, 70, 70), time += 200, 0, 10, 3);
        assertNull(turn.end());
        assertEquals("south", turn.view().heading());
    }

    @Test
    void sidewaysStepAndDropKeepTheReturnAxis() {
        for (int i = 0; i <= 20; i++) step(i);
        var turn = walk.sample(book, "wheat", new Vec3(18, 67, 84), time += 200, 1, 10, 3);
        assertEquals("west", turn.view().heading());
        assertEquals("turn", turn.reason());
        assertEquals(new Vec3(20, 70, 80), turn.end().feet());
    }

    @Test
    void shortPassAndJump() {
        for (int i = 0; i <= 9; i++) step(i);
        assertNull(step(7).end());
        for (int i = 6; i >= -5; i--) step(i);
        assertNull(step(-9).end());
        assertNull(step(-21).end());
        assertNull(step(-20).end());
        var warp = step(-7);
        assertEquals("teleport", warp.reason());
        assertEquals(-20, warp.end().feet().x());
    }

    @Test
    void oneWarningPausedAndLateEntry() {
        for (int i = 0; i <= 40; i++) step(i);
        assertNotNull(step(0).end());
        for (int i = 1; i < 25; i++) assertFalse(step(i).view().soon());
        var warning = step(25).view();
        assertTrue(warning.soon());
        assertEquals(3, warning.seconds());
        assertEquals("west", warning.next());
        for (int i = 26; i < 30; i++) assertFalse(step(i).view().soon());
        for (int i = 0; i < 6; i++) step(29);
        assertNull(step(29.5).view().seconds());
        walk = new FarmLaneWalk();
        for (int i = 26; i <= 40; i++) assertFalse(step(i).view().soon());
    }
}
