package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.Pad;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The thirty pads where Skyblocker (LGPL-3.0) and Odin (BSD-3) both have them. */
class TeleportRoomTest {
    private static final int[][] CELLS = {{4, 6}, {4, 14}, {4, 22}, {12, 22}, {20, 22}, {20, 14}, {20, 6}};

    private static Pad pad(RoomFrame frame, int x, int z) {
        var p = RealRooms.at(frame, x, 69, z);
        return new Pad((int) p.x(), (int) p.y(), (int) p.z());
    }

    private static Set<Pad> pads(RoomFrame frame) {
        var pads = new HashSet<Pad>();
        for (int[] cell : CELLS) {
            for (int i = 0; i < 4; i++) pads.add(pad(frame, cell[0] + 6 * (i % 2), cell[1] + 6 * (i / 2)));
        }
        pads.add(pad(frame, 15, 12));
        pads.add(pad(frame, 15, 14));
        assertEquals(30, pads.size());
        return pads;
    }

    @Test
    void theCentreIsTheStartAndTheEndInEveryRotation() {
        for (var frame : RealRooms.frames()) {
            var centre = Set.of(pad(frame, 15, 12), pad(frame, 15, 14));
            for (var layout : List.of(TeleportPads.read(pads(frame)), TeleportPads.read(pads(frame), frame))) {
                assertEquals(centre, layout.centre());
                assertEquals(30, layout.pads().size());
            }
            assertEquals(pad(frame, 15, 12), TeleportPads.read(pads(frame), frame).start());
            // Half the room is not loaded yet.
            var part = pads(frame);
            part.remove(pad(frame, 26, 28));
            part.remove(pad(frame, 4, 6));
            assertEquals(centre, TeleportPads.read(part).centre());
        }
    }

    /** Random mazes, each arrival facing the right pad: following the marks must reach it and soon. */
    @Test
    void followingTheMarksSolvesEveryMaze() {
        var random = new Random(550);
        int jumps = 0, games = 0;
        for (var frame : RealRooms.frames()) {
            for (int game = 0; game < 250; game++) {
                var layout = TeleportPads.read(pads(frame), frame);
                Pad start = pad(frame, 15, 12), end = pad(frame, 15, 14);
                var links = maze(layout, start, end, random);
                Pad goal = links.get(end);
                var log = new TeleportLog(layout);
                Pad from = start;
                double yaw = 0;
                int count = 0;
                while (true) {
                    assertTrue(++count <= 40, "going in circles");
                    Pad to = links.get(from);
                    log.jump(from, to);
                    if (to.equals(end)) break;
                    yaw = Math.toDegrees(Math.atan2(to.x() - goal.x(), goal.z() - to.z()));
                    log.look(to, TeleportRay.along(layout, to.top(), new Look((float) yaw, 0), layout.centre()));
                    var answer = log.answer();
                    if (answer.exact()) assertEquals(goal, answer.pad().orElseThrow());
                    Pad at = to;
                    from = answer.pad().filter(p -> p.equals(at) || TeleportPads.sameCell(p, at))
                            .orElseGet(() -> null);
                    if (from == null || log.used().contains(from) && !from.equals(goal)) {
                        from = log.next(to, yaw, answer).orElse(null);
                    }
                    // A dead end: every pad here is used. Go back through one of them, as a player does.
                    if (from == null) from = others(layout, to).get(random.nextInt(3));
                }
                jumps += count;
                games++;
            }
        }
        assertTrue((double) jumps / games < 9, "jumps per maze: " + (double) jumps / games);
    }

    private static List<Pad> others(TeleportPads.Layout layout, Pad at) {
        return layout.pads().stream().filter(p -> !p.equals(at) && !layout.centre().contains(p)
                && TeleportPads.sameCell(p, at)).toList();
    }

    /** Pads lead both ways. Every cell can be reached. */
    private static Map<Pad, Pad> maze(TeleportPads.Layout layout, Pad start, Pad end, Random random) {
        while (true) {
            var outer = new ArrayList<>(layout.pads());
            outer.removeAll(layout.centre());
            Collections.shuffle(outer, random);
            var links = new HashMap<Pad, Pad>();
            link(links, start, outer.get(0));
            link(links, end, outer.get(1));
            for (int i = 2; i < outer.size(); i += 2) link(links, outer.get(i), outer.get(i + 1));
            var reached = new HashSet<>(Set.of(outer.getFirst()));
            var open = new ArrayDeque<>(reached);
            while (!open.isEmpty()) {
                var at = open.poll();
                var next = others(layout, at).stream().collect(Collectors.toCollection(ArrayList::new));
                next.add(links.get(at));
                for (Pad p : next) if (!layout.centre().contains(p) && reached.add(p)) open.add(p);
            }
            if (reached.contains(outer.get(1))) return links;
        }
    }

    private static void link(Map<Pad, Pad> links, Pad a, Pad b) {
        links.put(a, b);
        links.put(b, a);
    }
}
