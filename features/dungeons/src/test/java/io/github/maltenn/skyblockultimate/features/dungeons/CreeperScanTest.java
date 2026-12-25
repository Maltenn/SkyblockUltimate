package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.CreeperScan.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CreeperScanTest {
    private final Vec3 base = new Vec3(0, 0, 0);
    private final Vec3 player = new Vec3(2, 0, 0);

    private BodySeen body(Vec3 feet) {
        return new BodySeen(1, CREEPER, "", feet, Box.around(feet, .6, 1.8));
    }

    private BlockSeen block(Vec3 corner) {
        return new BlockSeen(LANTERN, corner, BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    @Test
    void nearestSupportedBodyUsesActualBoxAndKeepsTheBaseAsALantern() {
        var target = body(base.add(.5, 1.05, .5));
        var memory = Memory.EMPTY.update(List.of(block(base), block(player.add(9,0,0))));
        var room = read(List.of(body(player), target, body(player.add(9,1,0))), player, memory).room();
        assertEquals(target.box().center(), room.centre());
        assertTrue(room.centreFromBody());
        assertEquals(base, room.base());
        assertTrue(room.endpoints().containsKey(base));
    }

    @Test
    void threeCrossingSegmentsButNotScatteredTargetsGiveTentativeCentre() {
        var points = List.of(base.add(6,0,0), base.add(-6,0,0), base.add(0,6,0),
                base.add(0,-6,0), base.add(0,0,6), base.add(0,0,-6));
        var rows = points.stream().map(this::block).toList();
        assertEquals("no_creeper", read(List.of(), player, Memory.EMPTY.update(rows.subList(0,3))).status());
        var room = read(List.of(), player, Memory.EMPTY.update(rows)).room();
        assertEquals(base.add(.5,.5,.5), room.centre());
        assertTrue(CreeperMatch.solve(room, player, List.of()).tentative());
    }

    @Test
    void updatesOutsideReadAndCurrentReadingWins() {
        Vec3 far = base.add(2,17,0);
        var memory = Memory.EMPTY.update(List.of(block(far))).update(List.of(block(base)));
        assertFalse(memory.blocks().get(far));
        memory = memory.change(new BlockChanged(LANTERN, PRISMARINE, far, 1));
        assertTrue(memory.blocks().get(far));
        assertFalse(memory.update(List.of(block(far))).blocks().get(far));
        assertFalse(memory.change(new BlockChanged(PRISMARINE, LANTERN, far, 2)).blocks().get(far));
    }

    @Test
    void countOnlyRaysExitingThroughTheTop() {
        var memory = Memory.EMPTY.update(List.of(block(base), block(base.add(2,-4,0)), block(base.add(15,1,0))));
        var room = read(List.of(body(base.add(.5,1,.5))), player, memory).room();
        assertEquals(1, CreeperMatch.solve(room, player, List.of()).outOfReach());
    }
}
