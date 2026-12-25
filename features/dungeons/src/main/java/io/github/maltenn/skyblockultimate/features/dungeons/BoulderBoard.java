package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.BoulderSolver.Push;

/** Origin is the corner block of (0,0). Depth points towards the entrance.
 * Facing the goal, right is (dz, -dx) in the XZ plane. */
record BoulderBoard(long boxes, int x, int z, int dx, int dz, int floor, boolean exact) {
    /** The board of the known room. Source: Skyblocker Boulder.java and Odin BoulderSolver.kt. */
    static BoulderBoard in(RoomFrame frame) {
        Vec3 corner = PuzzleRoom.world(frame, 25, 0, 25), next = PuzzleRoom.world(frame, 25, 0, 24);
        return new BoulderBoard(0, (int) corner.x(), (int) corner.z(), (int) (next.x() - corner.x()),
                (int) (next.z() - corner.z()), 0, true);
    }

    boolean has(int row, int col) {
        return (boxes & 1L << (row * 7 + col)) != 0;
    }

    BoulderBoard on(int y) {
        return new BoulderBoard(boxes, x, z, dx, dz, y, exact);
    }

    BoulderBoard with(long mask) {
        return new BoulderBoard(mask, x, z, dx, dz, floor, exact);
    }

    Vec3 cellCentre(int row, int col) {
        int depth = 3 * row + 1;
        int right = 3 * col + 1;
        return new Vec3(x + .5 + dx * depth + dz * right, floor + 1.5,
                z + .5 + dz * depth - dx * right);
    }

    Vec3 toWorldDirection(Push push) {
        return new Vec3(push.dr * dx + push.dc * dz, 0, push.dr * dz - push.dc * dx);
    }

    Vec3 faceCentre(int row, int col, Push push) {
        var dir = toWorldDirection(push);
        return cellCentre(row, col).add(-1.5 * dir.x(), 0, -1.5 * dir.z());
    }

    String text() {
        var s = new StringBuilder();
        for (int r = 0; r < 7; r++) {
            if (r > 0) s.append('\n');
            for (int c = 0; c < 7; c++) s.append(has(r, c) ? '#' : '.');
        }
        return s.toString();
    }

    static BoulderBoard parse(String text) {
        String cells = text.replace("\n", "").replace("\r", "");
        if (cells.length() != 49) throw new IllegalArgumentException(text);
        long mask = 0;
        for (int i = 0; i < 49; i++) if (cells.charAt(i) == '#') mask |= 1L << i;
        return new BoulderBoard(mask, 0, 0, 0, 1, 0, true);
    }
}
