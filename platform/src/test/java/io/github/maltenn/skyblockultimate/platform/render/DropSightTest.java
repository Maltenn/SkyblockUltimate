package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DropSightTest {
    private final DropSight sight = new DropSight();

    private EntityRenderState drop(int id) {
        var state = new EntityRenderState();
        state.x = id / 16.0;
        sight.collect(id, state, 0xFFFFAA00);
        return state;
    }

    @Test
    void corridorClearsTheFloorButRejectsWallAndCorner() {
        var camera = new Vec3(-3.5, 1.62, 0.5);
        var drop = new Vec3(3.5, 0.125, 0.5);
        assertTrue(DropSight.clear(camera, drop, pos -> pos.getY() >= 0));
        assertFalse(DropSight.clear(camera, drop, pos -> pos.getX() != -1));
        assertFalse(DropSight.clear(camera, drop, pos -> pos.getZ() != 1));
        assertFalse(DropSight.clear(camera, drop, pos -> pos.getX() != 3));
    }

    @Test
    void nearestVisibleFirstLeavingExistingGlowAlone() {
        sight.tick();
        var far = drop(5);
        var near = drop(4);
        var wall = drop(3);
        var hidden = drop(2);
        hidden.isInvisible = true;
        var glowing = drop(1);
        glowing.outlineColor = -1;
        sight.finish(Vec3.ZERO, 24, 1, e -> e.id != 3);
        assertEquals(0, far.outlineColor);
        assertEquals(0xFFFFAA00, near.outlineColor);
        assertEquals(0, wall.outlineColor);
        assertEquals(0, hidden.outlineColor);
        assertEquals(-1, glowing.outlineColor);
    }

    @Test
    void cacheFailsClosedOnMovementWallAndWarp() {
        sight.tick();
        var item = drop(4);
        sight.finish(Vec3.ZERO, 24, 1, e -> true);
        assertNotEquals(0, item.outlineColor);
        var moved = drop(4);
        sight.finish(new Vec3(1, 0, 0), 24, 1, e -> fail());
        assertEquals(0, moved.outlineColor);
        sight.invalidate(new BlockPos(0, 0, 0));
        var blocked = drop(4);
        sight.finish(Vec3.ZERO, 24, 1, e -> fail());
        assertEquals(0, blocked.outlineColor);
        sight.clear();
        sight.tick();
        var again = drop(4);
        sight.finish(Vec3.ZERO, 24, 1, e -> true);
        assertNotEquals(0, again.outlineColor);
    }

    @Test
    void walkingPastADropDoesNotMakeItsOutlineFlicker() {
        // Sprinting covers 0.28 blocks a tick, so three ticks leave the corridor checked at the start.
        for (int tick = 0; tick < 24; tick++) {
            sight.tick();
            for (int frame = 0; frame < 3; frame++) {
                var item = drop(4);
                sight.finish(new Vec3(0.28 * tick, 0, 0), 24, 40, e -> true);
                assertNotEquals(0, item.outlineColor, "tick " + tick);
            }
        }
    }

    @Test
    void rangeIncludesBoundaryAndSkipsFurtherChecks() {
        sight.tick();
        var outside = drop(129);
        var edge = drop(128);
        sight.finish(Vec3.ZERO, 8, 40, e -> {
            assertEquals(128, e.id);
            return true;
        });
        assertNotEquals(0, edge.outlineColor);
        assertEquals(0, outside.outlineColor);
    }

    @Test
    void fiveHundredObstructedItemsShareBudgetAcrossFrames() {
        var checked = new AtomicInteger();
        for (int tick = 1; tick <= 21; tick++) {
            sight.tick();
            int before = checked.get();
            for (int frame = 0; frame < 3; frame++) {
                for (int i = 500; i > 0; i--) drop(i);
                sight.finish(Vec3.ZERO, 48, 40, e -> {
                    assertEquals(checked.incrementAndGet(), e.id);
                    return false;
                });
            }
            assertTrue(checked.get() - before <= DropSight.BUDGET);
        }
        assertEquals(500, checked.get());
    }
}
