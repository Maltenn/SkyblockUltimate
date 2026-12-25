package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RoomBlocks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomWaysTest {
    private static final int TOP = 90;
    private final RoomBlocks room = new RoomBlocks(Set.of(0), TOP);
    private final RoomWays ways = new RoomWays(room.reader);
    private RoomInfo info = new RoomInfo("Andesite", "normal", "1x1", Set.of(0), new RoomFrame(-200, TOP, -200, 0));
    private List<RoomRoute> known = List.of();

    private RoomGoal goal(String kind, int x, int y, int z) {
        Vec3 block = at(x, y, z), local = info.frame().toRelative(block);
        return new RoomGoal(new RoomRoute.Step(kind, (int) local.x(), (int) local.y(), (int) local.z()), block);
    }

    private RoomRoute leg(Object... points) {
        var steps = new ArrayList<RoomRoute.Step>();
        for (int i = 0; i < points.length; i += 4)
            steps.add(new RoomRoute.Step((String) points[i], (int) points[i + 1], (int) points[i + 2] - TOP, (int) points[i + 3]));
        return new RoomRoute("Andesite", false, steps);
    }

    private RoomWay settle(Vec3 feet, RoomGoal... goals) {
        RoomWay way = null;
        for (int tick = 0; tick < 200; tick++) {
            room.reader.tick();
            ways.think();
            if (tick % 2 > 0) continue;
            ways.enter(info, feet, List.of(goals), known);
            way = ways.lead(feet);
        }
        return way;
    }

    @Test void theDirectionFirstThenAWayAroundTheWall() {
        room.fill(15, 70, 1, 15, 89, 24, WALL);
        var goal = goal("chest", 27, 70, 5);
        ways.enter(info, at(3.5, 70, 5.5), List.of(goal), known);
        assertTrue(ways.lead(at(3.5, 70, 5.5)).points().isEmpty());
        var way = settle(at(3.5, 70, 5.5), goal);
        assertFalse(way.walked());
        assertTrue(way.arrives());
        assertTrue(way.points().size() > 2, way.toString());
        for (int i = 1; i < way.points().size(); i++) assertTrue(room.clear(way.points().get(i - 1), way.points().get(i)));
        assertSame(way, settle(at(3.5, 70, 6.5), goal), "stays while the player follows it");
        assertNotSame(way, settle(at(10.5, 70, 5.5), goal), "and comes anew when they leave it");
        assertNull(settle(at(3.5, 70, 5.5)));
    }

    @Test void nearByFootGoesBeforeNearThroughTheWall() {
        room.fill(15, 70, 1, 15, 89, 24, WALL);
        Vec3 feet = at(12.5, 70, 3.5);
        var behind = goal("chest", 19, 70, 3);
        var open = goal("chest", 2, 70, 14);
        assertEquals(open, settle(feet, behind, open).goal());
        assertEquals(behind, settle(at(17.5, 70, 8.5), behind, open).goal());
    }

    @Test void aSecretBehindAClosedWallWaitsAndTheWayEndsBesideIt() {
        room.fill(15, 70, 1, 15, 89, 29, WALL);
        Vec3 feet = at(3.5, 70, 25.5);
        var shut = goal("chest", 20, 70, 5);
        var open = goal("chest", 3, 70, 2);
        assertEquals(open, settle(feet, shut, open).goal());
        var way = settle(feet, shut);
        assertFalse(way.arrives());
        assertEquals(at(14.5, 70, 5.5), way.points().getLast());
        // The wall opens.
        room.fill(15, 70, 10, 15, 73, 12, 0);
        way = settle(feet, shut);
        assertTrue(way.arrives());
        assertTrue(way.points().stream().anyMatch(p -> p.x() > -185), way.toString());
    }

    @Test void aMereDirectionTurnsToWhatIsNear() {
        // No ground to read, as without the service: only the direction, for the whole visit.
        room.loaded = false;
        var one = goal("chest", 3, 70, 3);
        var two = goal("chest", 27, 70, 27);
        assertEquals(one, settle(at(5.5, 70, 5.5), one, two).goal());
        assertEquals(one, settle(at(8.5, 70, 8.5), one, two).goal());
        var way = settle(at(25.5, 70, 25.5), one, two);
        assertEquals(two, way.goal(), "the player walked across the room");
        assertTrue(way.points().isEmpty());
    }

    @Test void theWalkedWayWinsUnlessItIsMuchLonger() {
        var goal = goal("chest", 27, 70, 15);
        known = List.of(leg("walk", 2, 70, 15, "walk", 14, 70, 17, "walk", 26, 70, 15, "chest", 27, 70, 15));
        var way = settle(at(3.5, 70, 15.5), goal);
        assertTrue(way.walked());
        assertEquals(3, way.points().size());
        assertFalse(settle(at(20.5, 70, 27.5), goal).walked(), "far from it");
        known = List.of(leg("walk", 2, 70, 15, "walk", 2, 70, 28, "walk", 26, 70, 28, "walk", 26, 70, 16, "chest", 27, 70, 15));
        assertFalse(settle(at(3.5, 70, 15.5), goal).walked(), "a detour of old");
        // Behind a wall nearby is not on the way.
        room.fill(1, 70, 13, 25, 89, 13, WALL);
        known = List.of(leg("walk", 2, 70, 15, "walk", 26, 70, 15, "chest", 27, 70, 15));
        way = settle(at(10.5, 70, 11.5), goal);
        assertFalse(way.walked());
        for (int i = 1; i < way.points().size(); i++) assertTrue(room.clear(way.points().get(i - 1), way.points().get(i)));
    }

    @Test void warpsAreKeptWhereNobodyCanWalk() {
        room.fill(20, 78, 1, 29, 78, 29, WALL);
        var goal = goal("chest", 27, 79, 15);
        assertFalse(settle(at(3.5, 70, 15.5), goal).arrives());
        known = List.of(leg("walk", 2, 70, 3, "walk", 10, 70, 3, "warp", 22, 79, 3, "walk", 26, 79, 14, "chest", 27, 79, 15));
        var way = settle(at(3.5, 70, 15.5), goal);
        assertTrue(way.walked(), "the only way there is");
        assertEquals("warp", way.kinds().get(2));
    }

    @Test void theirOwnLeverGoesFirstOnlyWhileTheWayIsShut() {
        room.fill(15, 70, 1, 15, 89, 29, WALL);
        var chest = goal("chest", 27, 70, 5);
        var lever = goal("lever", 2, 71, 28);
        Vec3 feet = at(12.5, 70, 5.5);
        assertEquals(chest, settle(feet, chest, lever).goal(), "nobody knows what the lever does");
        known = List.of(leg("lever", 2, 71, 28, "walk", 3, 70, 28, "walk", 26, 70, 5, "chest", 27, 70, 5));
        var way = settle(feet, chest, lever);
        assertEquals(lever, way.goal());
        assertTrue(way.arrives());
        assertEquals(chest, settle(feet, chest).goal(), "pulled");
        room.fill(15, 70, 10, 15, 73, 12, 0);
        assertEquals(chest, settle(feet, chest, lever).goal(), "someone else opened it");
    }

    @Test void legsOfDifferentVisitsMakeTheOrder() {
        // Upstairs, one after the other; only the first is known from the floor.
        room.fill(1, 78, 1, 29, 78, 12, WALL).fill(1, 78, 18, 29, 78, 29, WALL);
        var one = goal("chest", 5, 79, 5);
        var two = goal("chest", 5, 79, 25);
        known = List.of(leg("walk", 15, 70, 15, "warp", 5, 79, 7, "chest", 5, 79, 5),
                leg("chest", 5, 79, 5, "walk", 5, 79, 11, "warp", 5, 79, 19, "walk", 5, 79, 24, "chest", 5, 79, 25));
        assertEquals(one, settle(at(15.5, 70, 15.5), two, one).goal());
        var way = settle(at(5.5, 79, 7.5), two);
        assertTrue(way.walked());
        assertEquals("warp", way.kinds().get(1));
    }

    @Test void anyRotationAndBlocksThatAreNotLoadedYet() {
        room.fill(15, 70, 1, 15, 89, 24, WALL);
        for (int degrees : new int[] {0, 90, 180, 270}) {
            var clay = RoomFrame.corners(Set.of(0), TOP).get(degrees / 90);
            info = new RoomInfo("Andesite", "normal", "1x1", Set.of(0), new RoomFrame((int) clay.x(), TOP, (int) clay.z(), degrees));
            assertTrue(settle(at(3.5, 70, 5.5), goal("chest", 27, 70, 5)).arrives());
            ways.leave();
        }
        room.loaded = false;
        assertTrue(settle(at(3.5, 70, 5.5), goal("chest", 27, 70, 5)).points().isEmpty());
        room.loaded = true;
        assertTrue(settle(at(3.5, 70, 5.5), goal("chest", 27, 70, 5)).arrives());
        ways.leave();
        assertFalse(room.reader.reading());
    }

    /** The largest room there is, full of pillars, with ten secrets. */
    @Test void theLargestRoomStaysWithinTheBudget() {
        var cells = Set.of(0, 1, 6, 7);
        var big = new RoomBlocks(cells, 140);
        for (int x = 4; x < 60; x += 4) for (int z = 4; z < 60; z += 4) big.fill(x, 70, z, x, 70 + (x * 7 + z * 3) % 20, z, WALL);
        for (int y : new int[] {76, 83, 90}) big.fill(2, y, 2, 40, y, 40, WALL);
        var counted = new RoomWaysFuzzTest.Counted(big.reader);
        var ways = new RoomWays(counted);
        var info = new RoomInfo("Andesite", "normal", "2x2", cells, new RoomFrame(-200, 140, -200, 0));
        var goals = new ArrayList<RoomGoal>();
        for (int i = 0; i < 10; i++) goals.add(goal("chest", 3 + i * 6, 70, 3 + i * 17 % 56));
        Vec3 feet = at(2.5, 70, 2.5);
        int shown = -1;
        long most = 0;
        // The same work every round: the fastest one is the work itself, not the machine.
        long[] fastest = new long[600];
        Arrays.fill(fastest, Long.MAX_VALUE);
        for (int round = 0; round < 8; round++) {
            ways.leave();
            shown = -1;
            for (int tick = 0; tick < 600; tick++) {
                big.reader.tick();
                long begin = System.nanoTime(), before = counted.reads;
                ways.think();
                most = Math.max(most, counted.reads - before);
                if (tick % 2 == 0) {
                    ways.enter(info, feet, goals, List.of());
                    if (!ways.lead(feet).points().isEmpty() && shown < 0) shown = tick;
                }
                fastest[tick] = Math.min(fastest[tick], System.nanoTime() - begin);
            }
        }
        long longest = Arrays.stream(fastest).max().orElseThrow(), all = Arrays.stream(fastest).sum();
        System.out.println("way shown after " + shown + " ticks, longest " + longest / 1000 + " us, all " + all / 1000 + " us, most blocks read " + most);
        // Counted, not timed: the same on every machine.
        assertTrue(most <= RoomWaysFuzzTest.READS, "blocks read in one tick: " + most);
        long still = allocated();
        for (int i = 0; i < 100; i++) {
            ways.think();
            ways.enter(info, feet, goals, List.of());
            ways.lead(feet);
        }
        assertTrue(allocated() - still < 100 * 200, "nothing to do costs " + (allocated() - still) / 100);
        assertTrue(shown >= 0 && shown <= 100, "shown after " + shown);
        // Several times what is normal: this only catches disasters.
        assertTrue(longest < 8_000_000L && all < 300_000_000L, longest + " " + all);
    }

    private static long allocated() {
        return ((com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean()).getCurrentThreadAllocatedBytes();
    }
}
