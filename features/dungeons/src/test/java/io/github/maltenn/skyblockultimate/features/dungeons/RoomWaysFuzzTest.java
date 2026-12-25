package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RoomBlocks.WALL;
import static io.github.maltenn.skyblockultimate.features.dungeons.RoomBlocks.at;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.GroundReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A player who does everything at once: runs, is thrown about, changes rooms in the middle of a search, while walls come and
 * go, the ground unloads and secrets are taken. What is led to always exists, what is drawn can be walked, and no tick reads
 * more blocks than its share. Blocks read are counted instead of time, so that a slow machine changes nothing.
 */
class RoomWaysFuzzTest {
    private static final int TOP = RoomWalkFuzzTest.TOP;
    /** Blocks read in one tick at most. The search itself is counted in places and reads none. */
    static final int READS = 40_000;

    static final class Counted implements GroundBlocks {
        private final GroundReader inner;
        long reads;

        Counted(GroundReader inner) { this.inner = inner; }

        @Override public boolean available() { return inner.available(); }

        @Override public Ground read(Vec3 min, Vec3 max) {
            var ground = inner.read(min, max);
            return new Ground() {
                @Override public boolean ready() { return ground.ready(); }
                @Override public int version() { return ground.version(); }
                @Override public int at(int x, int y, int z) {
                    reads++;
                    return ground.at(x, y, z);
                }
                @Override public void close() { ground.close(); }
            };
        }
    }

    private final Random r = new Random();
    private RoomBlocks room;
    private Counted counted;
    private RoomWays ways;
    private RoomInfo info;
    private Vec3 feet;
    private List<RoomGoal> goals;
    private List<RoomRoute> known;
    private RoomWay way;
    private int size, tick;
    private long most;

    private RoomGoal goal(String kind, Vec3 block) {
        Vec3 local = info.frame().toRelative(block);
        return new RoomGoal(new RoomRoute.Step(kind, (int) local.x(), (int) local.y(), (int) local.z()), block);
    }

    private Vec3 somewhere() { return at(1 + r.nextInt(size - 1), 70 + (r.nextInt(3) == 0 ? r.nextInt(8) : 0), 1 + r.nextInt(size - 1)); }

    private void newGoals() {
        goals = new ArrayList<>();
        for (int i = r.nextInt(13); i > 0; i--) goals.add(goal(List.of("chest", "item", "bat", "lever", "essence").get(r.nextInt(5)), somewhere()));
        known = List.of();
    }

    private void newRoom(Set<Integer> cells) {
        info = new RoomInfo("Andesite", "normal", "1x1", cells, RoomFrame.at(RoomFrame.corners(cells, TOP), r.nextInt(4) * 90));
        newGoals();
    }

    private void newLegs() {
        var legs = new ArrayList<RoomRoute>();
        for (int i = r.nextInt(4); i > 0 && !goals.isEmpty(); i--) {
            var steps = new ArrayList<RoomRoute.Step>();
            if (r.nextBoolean()) steps.add(goals.get(r.nextInt(goals.size())).step());
            for (int k = 1 + r.nextInt(5); k > 0; k--) {
                var step = goal(List.of("walk", "walk", "warp", "pearl").get(r.nextInt(4)), somewhere()).step();
                steps.add(step);
            }
            steps.add(goals.get(r.nextInt(goals.size())).step());
            legs.add(new RoomRoute("Andesite", false, steps));
        }
        known = List.copyOf(legs);
    }

    private void run(int ticks) {
        for (int i = 0; i < ticks; i++, tick++) {
            room.reader.tick();
            long before = counted.reads;
            ways.think();
            most = Math.max(most, counted.reads - before);
            if (tick % 2 > 0) continue;
            ways.enter(info, feet, goals, known);
            way = ways.lead(feet);
            if (goals.stream().allMatch(RoomGoal::lever)) assertNull(way);
            else {
                assertTrue(goals.contains(way.goal()), "led to a secret that is gone");
                assertEquals(way.points().size(), way.kinds().size());
                assertFalse(way.arrives() && way.points().isEmpty());
            }
        }
    }

    @Test void anythingInAnyOrder() {
        var single = new RoomBlocks(Set.of(0), TOP);
        var bent = new RoomBlocks(Set.of(0, 1, 6), TOP);
        int arrived = 0, beside = 0, direction = 0;
        for (int seed = 0; seed < 40; seed++) {
            r.setSeed(seed);
            boolean big = seed % 4 == 3;
            size = big ? 62 : 30;
            room = (big ? bent : single).empty();
            room.loaded = true;
            RoomWalkFuzzTest.scatter(r, room, size, true);
            counted = new Counted(room.reader);
            ways = new RoomWays(counted);
            var all = big ? Set.of(0, 1, 6) : Set.of(0);
            newRoom(all);
            feet = somewhere();
            tick = 0;
            for (int step = 0; step < 150; step++) {
                switch (r.nextInt(12)) {
                    case 0, 1, 2 -> run(1 + r.nextInt(40));
                    case 3 -> feet = somewhere();
                    case 4, 5 -> feet = feet.add(r.nextDouble() * 3 - 1.5, r.nextInt(4) == 0 ? r.nextDouble() : 0, r.nextDouble() * 3 - 1.5);
                    case 6 -> {
                        int x = 1 + r.nextInt(size - 5), z = 1 + r.nextInt(size - 5);
                        room.fill(x, 70, z, x + r.nextInt(4), 70 + r.nextInt(4), z + r.nextInt(4), r.nextBoolean() ? WALL : 0);
                    }
                    case 7 -> newGoals();
                    case 8 -> {
                        if (!goals.isEmpty()) goals = new ArrayList<>(goals.subList(1, goals.size()));
                    }
                    case 9 -> newRoom(big && r.nextBoolean() ? Set.of(r.nextBoolean() ? 0 : 6) : all);
                    case 10 -> newLegs();
                    default -> {
                        if (r.nextBoolean()) ways.leave();
                        else {
                            room.loaded = !room.loaded;
                            room.reader.reset();
                        }
                    }
                }
                run(1);
            }
            // Then quiet: the ways are those of someone who has just come in.
            room.loaded = true;
            room.reader.reset();
            known = List.of();
            run(1200);
            if (way == null) {
                ways.leave();
                assertFalse(room.reader.reading(), "seed " + seed);
                continue;
            }
            long before = counted.reads;
            var settled = way;
            run(40);
            assertEquals(before, counted.reads, "seed " + seed + ": nothing to do reads nothing");
            assertSame(settled, way);
            var fresh = new RoomWays(room.reader);
            RoomWay first = null;
            for (int i = 0; i < 1200; i++) {
                room.reader.tick();
                fresh.think();
                fresh.enter(info, feet, List.of(way.goal()), known);
                first = fresh.lead(feet);
            }
            assertEquals(first.arrives(), way.arrives(), "seed " + seed + " " + way.goal());
            assertEquals(first.points(), way.points(), "seed " + seed);
            if (way.arrives()) arrived++;
            else if (way.points().isEmpty()) direction++;
            else beside++;
            var ground = RoomWalkFuzzTest.ground(room, info.cells());
            for (int i = 1; i < way.points().size(); i++)
                assertTrue(RoomWalkFuzzTest.passable(ground, way.points().get(i - 1), way.points().get(i)), "seed " + seed + " " + way);
            ground.close();
            fresh.leave();
            ways.leave();
            assertFalse(room.reader.reading(), "seed " + seed);
        }
        System.out.println("most blocks read in a tick " + most + ", arrived " + arrived + ", beside " + beside + ", direction " + direction);
        assertTrue(arrived >= 8 && beside + direction >= 3, arrived + " " + beside + " " + direction);
        assertTrue(most <= READS, "blocks read in one tick: " + most);
    }
}
