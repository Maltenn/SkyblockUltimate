package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.stream.Stream;

/** The known places of the Creeper Beams room. The solver itself still works from what it reads. */
final class CreeperPlaces {
    static final String ROOM = "Creeper Beams";
    private static final int FLOOR = 69;

    record Pair(Vec3 a, Vec3 b) {}

    static final List<Pair> PAIRS = PuzzleData.rows("creeper_beams").stream()
            .map(f -> new Pair(place(f, 0), place(f, 3))).toList();

    private CreeperPlaces() {
    }

    private static Vec3 place(String[] f, int at) {
        return new Vec3(Integer.parseInt(f[at]), Integer.parseInt(f[at + 1]), Integer.parseInt(f[at + 2]));
    }

    /** Lanterns above what the block search sees from the floor. */
    static List<Vec3> high(RoomFrame frame) {
        return PAIRS.stream().flatMap(p -> Stream.of(p.a, p.b)).filter(p -> p.y() > FLOOR + CreeperScan.VERTICAL)
                .map(p -> PuzzleRoom.world(frame, p.x(), p.y(), p.z())).toList();
    }

    /** The middle of the creeper, which every beam has to cross. */
    static Vec3 centre(RoomFrame frame) {
        return PuzzleRoom.world(frame, 15, 74, 15).add(.5, 1.85, .5);
    }

    static boolean inside(RoomFrame frame, Vec3 block) {
        var p = frame.toRelative(block);
        return p.x() >= 0 && p.x() <= 30 && p.z() >= 0 && p.z() <= 30;
    }
}
