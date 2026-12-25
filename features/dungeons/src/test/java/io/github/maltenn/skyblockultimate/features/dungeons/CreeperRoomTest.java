package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The solver on every board the room can show, by the lantern pairs Odin (BSD-3) records. */
class CreeperRoomTest {
    private static Set<Set<Vec3>> pairs(RoomFrame frame, int subset) {
        var pairs = new HashSet<Set<Vec3>>();
        for (int i = 0; i < CreeperPlaces.PAIRS.size(); i++) {
            var p = CreeperPlaces.PAIRS.get(i);
            if ((subset >> i & 1) == 1) pairs.add(Set.of(RealRooms.at(frame, p.a().x(), p.a().y(), p.a().z()),
                    RealRooms.at(frame, p.b().x(), p.b().y(), p.b().z())));
        }
        return pairs;
    }

    @Test
    void everyBoardInEveryRotation() {
        assertEquals(11, CreeperPlaces.PAIRS.size());
        for (var frame : RealRooms.frames()) {
            for (int subset = 1; subset < 1 << 11; subset++) {
                // Hypixel lights four or five pairs.
                if (Integer.bitCount(subset) > 6) continue;
                var pairs = pairs(frame, subset);
                var lit = new HashMap<Vec3, Boolean>();
                pairs.forEach(pair -> pair.forEach(p -> lit.put(p, false)));
                // A lantern of the next room must not join.
                lit.put(RealRooms.at(frame, 40, 74, 15), false);
                var room = CreeperScan.read(List.of(), new Vec3(0, 70, 0), new CreeperScan.Memory(lit), frame).room();
                var plan = CreeperMatch.solve(room, room.centre(), List.of());
                assertFalse(plan.tentative());
                assertEquals(pairs, plan.beams().stream().map(b -> Set.of(b.a(), b.b())).collect(Collectors.toSet()),
                        "rotation " + frame.degrees() + " board " + Integer.toBinaryString(subset));
            }
        }
    }

    @Test
    void allLanternsAtOnce() {
        var frame = RealRooms.frames().getFirst();
        var pairs = pairs(frame, (1 << 11) - 1);
        var lit = new HashMap<Vec3, Boolean>();
        pairs.forEach(pair -> pair.forEach(p -> lit.put(p, false)));
        var room = CreeperScan.read(List.of(), new Vec3(0, 70, 0), new CreeperScan.Memory(lit), frame).room();
        var plan = CreeperMatch.solve(room, room.centre(), List.of());
        assertEquals(pairs, plan.beams().stream().map(b -> Set.of(b.a(), b.b())).collect(Collectors.toSet()));
    }

    @Test
    void onlyTheCeilingIsOutOfReachFromTheFloor() {
        var frame = RealRooms.frames().get(1);
        assertEquals(Set.of(RealRooms.at(frame, 15, 84, 13), RealRooms.at(frame, 18, 82, 8)),
                Set.copyOf(CreeperPlaces.high(frame)));
    }
}
