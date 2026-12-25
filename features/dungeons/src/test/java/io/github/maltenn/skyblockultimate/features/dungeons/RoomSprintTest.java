package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RoomBlocks.WALL;
import static io.github.maltenn.skyblockultimate.features.dungeons.RoomBlocks.at;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Someone who sprints along the line through the large rooms, and what they see of it on the way. */
class RoomSprintTest {
    private static final int TOP = 100;

    private void sprint(Set<Integer> cells, int wide, int deep, long seed, double speed) {
        var r = new Random(seed);
        var room = new RoomBlocks(cells, TOP);
        // Walls with a gap each, and pillars.
        for (int x = 8; x < wide; x += 9) {
            int gap = 2 + r.nextInt((cells.size() == 3 && x > 30 ? 30 : deep) - 6);
            room.fill(x, 70, 1, x, 80, gap - 1, WALL).fill(x, 70, gap + 3, x, 80, deep - 1, WALL);
        }
        for (int i = 0; i < wide * deep / 40; i++) {
            int x = 1 + r.nextInt(wide - 1), z = 1 + r.nextInt(deep - 1);
            if (x % 9 != 8) room.fill(x, 70, z, x, 74, z, WALL);
        }
        var info = new RoomInfo("Andesite", "normal", "1x1", cells, RoomFrame.at(RoomFrame.corners(cells, TOP), 0));
        var goals = new ArrayList<RoomGoal>();
        while (goals.size() < 7) {
            int x = 2 + r.nextInt(wide - 3), z = 2 + r.nextInt(deep - 3);
            Vec3 block = at(x, 70, z);
            if (x % 9 == 8 || !RoomWalk.belongs((int) block.x(), (int) block.z(), cells)) continue;
            Vec3 local = info.frame().toRelative(block);
            goals.add(new RoomGoal(new RoomRoute.Step("chest", (int) local.x(), (int) local.y(), (int) local.z()), block));
        }
        var ways = new RoomWays(room.reader);
        var guide = new RouteGuide();
        Vec3 feet = at(2.5, 70, 2.5);
        RoomGoal shown = null;
        RoomWay last = null;
        var laid = new HashMap<Vec3, Shape.Line>();
        int fresh = 0, moved = 0, tick = 0, first = -1;
        var when = new ArrayList<Integer>();
        for (; tick < 4000 && !goals.isEmpty(); tick++) {
            room.reader.tick();
            ways.think();
            RoomWay way = last;
            if (tick % 2 == 0) {
                ways.enter(info, feet, goals, List.of());
                way = ways.lead(feet);
                var shapes = guide.draw(way, "1/7", feet);
                if (way != last) laid.clear();
                for (var shape : shapes) {
                    if (!(shape instanceof Shape.Line l) || l.from().distanceTo(feet) < 3 || l.to().distanceTo(feet) < 3) continue;
                    var before = laid.putIfAbsent(l.to(), l);
                    if (before != null && !before.equals(l)) moved++;
                }
            }
            if (way != last && last != null && way.goal().equals(last.goal())) fresh++;
            if (shown != null && goals.contains(shown) && !way.goal().equals(shown)) when.add(tick);
            shown = way.goal();
            last = way;
            if (way.points().isEmpty()) continue;
            var spot = way.nearest(feet, 0, way.points().size());
            int next = spot.index() + 1;
            if (next < way.points().size() && feet.distanceTo(way.points().get(next)) < .01) next++;
            Vec3 to = next < way.points().size() ? way.points().get(next) : feet;
            double left = feet.distanceTo(to);
            if (first < 0) first = tick;
            if (way.arrives() && feet.distanceTo(way.goal().centre()) < 3 || left < .01) {
                goals.remove(way.goal());
                continue;
            }
            double step = Math.min(speed, left);
            feet = feet.add((to.x() - feet.x()) / left * step, 0, (to.z() - feet.z()) / left * step);
        }
        String run = cells + " at " + speed + ", seed " + seed;
        assertTrue(goals.isEmpty(), run + ": every secret is reached");
        assertEquals(0, moved, run + ": a line ahead stays where it is while the way is the same");
        assertTrue(fresh <= 1, run + ": the same way is laid anew only once the ground is known, not " + fresh + " times");
        int begun = first;
        assertTrue(when.size() <= 1 && when.stream().allMatch(t -> t <= begun + 20), run + ": the goal changed at " + when);
    }

    @Test void theGoalAndTheLineAheadHoldStill() {
        for (double speed : new double[] {.28, .9}) {
            for (long seed = 0; seed < 6; seed++) {
                sprint(Set.of(0, 1, 6, 7), 62, 62, seed, speed);
                sprint(Set.of(0, 1, 6), 62, 62, seed, speed);
                sprint(Set.of(0, 1, 2, 3), 126, 30, seed, speed);
            }
        }
    }
}
