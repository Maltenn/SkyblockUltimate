package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.SilverfishBoard.*;
import java.util.*;
import java.util.function.Function;

final class SilverfishScan {
    static final Set<String> FLOOR = Set.of("minecraft:ice", "minecraft:packed_ice");
    static final String SILVERFISH = "minecraft:silverfish";
    static final int HORIZONTAL = 24;
    static final int VERTICAL = 3;
    private static final int SIZE = 17;

    record Read(Optional<SilverfishBoard> board, Cell fish, String status) {}
    record Snapshot(Vec3 base, Map<Vec3, Optional<String>> floor) {}

    static Read read(List<BlockSeen> blocks, Function<Vec3, Optional<String>> above, boolean available,
                     List<BodySeen> bodies, Vec3 player, Vec3 entry) {
        return read(snapshot(blocks, above, available, bodies, player), entry);
    }

    static Snapshot snapshot(List<BlockSeen> blocks, Function<Vec3, Optional<String>> above,
                             boolean available, List<BodySeen> bodies, Vec3 player) {
        return snapshot(null, blocks, above, available, bodies, player);
    }

    /**
     * What the room looks like, or {@code before} itself while nothing in it changed. The room is read five times a
     * second for as long as the puzzle is open, and the fish and the walls hardly ever move.
     */
    static Snapshot snapshot(Snapshot before, List<BlockSeen> blocks, Function<Vec3, Optional<String>> above,
                             boolean available, List<BodySeen> bodies, Vec3 player) {
        var floor = before != null && same(before.floor, blocks, above, available) ? before.floor : null;
        if (floor == null) {
            floor = new HashMap<>();
            for (var block : blocks) {
                if (isFloor(block)) floor.put(block.position(), above(block, above, available));
            }
        }
        Vec3 base = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (var body : bodies) {
            if (!SILVERFISH.equals(body.type())) continue;
            double feet = body.box().min().y();
            if (Math.abs(feet - Math.rint(feet)) > .20000001) continue;
            Cell c = SilverfishBoard.cellAt(body.position());
            var pos = new Vec3(c.x(), Math.rint(feet) - 1, c.z());
            double distance = body.position().distanceTo(player);
            if (distance < nearest && floor.containsKey(pos)) {
                nearest = distance;
                base = pos;
            }
        }
        return before != null && floor == before.floor && Objects.equals(base, before.base) ? before
                : new Snapshot(base, floor);
    }

    private static boolean isFloor(BlockSeen block) {
        return block.holder() == BlockSeen.Holder.PLACED && FLOOR.contains(block.block());
    }

    private static Optional<String> above(BlockSeen block, Function<Vec3, Optional<String>> above, boolean available) {
        return available ? above.apply(block.position()) : Optional.empty();
    }

    /** Whether {@code blocks} hold exactly this floor. The scan reads each place once, so equal counts are enough. */
    private static boolean same(Map<Vec3, Optional<String>> floor, List<BlockSeen> blocks,
                                Function<Vec3, Optional<String>> above, boolean available) {
        int count = 0;
        for (var block : blocks) {
            if (!isFloor(block)) continue;
            if (!above(block, above, available).equals(floor.get(block.position()))) return false;
            count++;
        }
        return count == floor.size();
    }

    /**
     * Reads the seventeen by seventeen cells of the known room. The fish stops at their edge, and the three
     * middle cells of the far row are the way out. Source: Skyblocker IcePath.java.
     */
    static Read read(Snapshot snapshot, RoomFrame frame) {
        if (snapshot.base == null) return new Read(Optional.empty(), null, "reading");
        int y = (int) snapshot.base.y();
        Cell fish = SilverfishBoard.cellAt(snapshot.base);
        Vec3 a = PuzzleRoom.world(frame, 7, 0, 8), b = PuzzleRoom.world(frame, 7 + SIZE - 1, 0, 8 + SIZE - 1);
        int x = (int) Math.min(a.x(), b.x()), z = (int) Math.min(a.z(), b.z());
        var free = new HashSet<Cell>();
        int[] rows = new int[SIZE], columns = new int[SIZE];
        boolean available = true;
        for (int i = 0; i < SIZE * SIZE; i++) {
            var cell = new Cell(x + i % SIZE, z + i / SIZE);
            var above = snapshot.floor.get(new Vec3(cell.x(), y, cell.z()));
            if (above == null) continue;
            rows[i / SIZE]++;
            columns[i % SIZE]++;
            if (above.isEmpty()) available = false;
            if (above.orElse("minecraft:air").equals("minecraft:air")) free.add(cell);
        }
        // A row or column without most of its floor is out of reach or in a chunk that has not come yet, not a wall.
        for (int i = 0; i < SIZE; i++) {
            if (Math.min(rows[i], columns[i]) * 2 < SIZE) return new Read(Optional.empty(), fish, "reading");
        }
        if (!free.contains(fish)) return new Read(Optional.empty(), fish, "unreadable");
        var exits = new LinkedHashSet<Cell>();
        for (int i = 14; i <= 16; i++) {
            var cell = SilverfishBoard.cellAt(PuzzleRoom.world(frame, i, 0, 24));
            if (free.contains(cell)) exits.add(cell);
        }
        return new Read(Optional.of(new SilverfishBoard(x, z, SIZE, SIZE, y, free, available, exits, true)), fish,
                exits.isEmpty() ? "no_exit" : "ready");
    }

    static Read read(Snapshot snapshot, Vec3 entry) {
        Vec3 base = snapshot.base;
        if (base == null) return new Read(Optional.empty(), null, "reading");
        boolean available = true;

        int y = (int) base.y();
        Cell fish = SilverfishBoard.cellAt(base);
        var remaining = new HashSet<Cell>();
        for (Vec3 p : snapshot.floor.keySet()) if (p.y() == y) remaining.add(SilverfishBoard.cellAt(p));
        var cells = component(remaining, fish);
        int x = fish.x(), z = fish.z(), right = x, bottom = z;
        var walls = new HashSet<Cell>();
        for (Cell c : cells) {
            x = Math.min(x, c.x());
            right = Math.max(right, c.x());
            z = Math.min(z, c.z());
            bottom = Math.max(bottom, c.z());
            if (available) {
                var id = snapshot.floor.getOrDefault(new Vec3(c.x(), y, c.z()), Optional.empty());
                if (id.isEmpty()) available = false;
                else if (!id.get().equals("minecraft:air")) walls.add(c);
            }
        }
        if (available) cells.removeAll(walls);
        if (!cells.contains(fish)) return new Read(Optional.empty(), fish, "unreadable");

        if (right - x + 1 == SIZE && bottom - z + 1 == SIZE) {
            // The real board has no rim: its edge is open all around, and only the far middle is the way out.
            return new Read(Optional.of(new SilverfishBoard(x, z, SIZE, SIZE, y, cells, available,
                    farMiddle(x, z, entry, cells), false)), fish, "ready");
        }
        var border = new LinkedHashSet<Cell>();
        for (Cell c : cells) {
            if (c.x() == x || c.x() == right || c.z() == z || c.z() == bottom) border.add(c);
        }
        int groups = 0;
        double farthest = -1;
        Set<Cell> exits = Set.of();
        while (!border.isEmpty()) {
            groups++;
            var group = component(border, border.getFirst());
            // Compare the closest approach to each opening, even for a wide gate.
            double distance = Double.POSITIVE_INFINITY;
            for (Cell c : group)
                distance = Math.min(distance, new Vec3(c.x() + .5, y + 1, c.z() + .5).distanceTo(entry));
            if (distance > farthest) {
                farthest = distance;
                exits = group;
            }
        }
        var board = new SilverfishBoard(x, z, right - x + 1, bottom - z + 1, y, cells,
                available, exits, groups == 1);
        return new Read(Optional.of(board), fish, groups == 0 ? "no_exit" : "ready");
    }

    private static Set<Cell> farMiddle(int x, int z, Vec3 entry, Set<Cell> cells) {
        double dx = x + SIZE / 2.0 - entry.x(), dz = z + SIZE / 2.0 - entry.z();
        boolean along = Math.abs(dx) > Math.abs(dz);
        int edge = (along ? dx : dz) > 0 ? SIZE - 1 : 0;
        var exits = new LinkedHashSet<Cell>();
        for (int i = SIZE / 2 - 1; i <= SIZE / 2 + 1; i++) {
            var cell = along ? new Cell(x + edge, z + i) : new Cell(x + i, z + edge);
            if (cells.contains(cell)) exits.add(cell);
        }
        return exits;
    }

    private static Set<Cell> component(Set<Cell> remaining, Cell seed) {
        var found = new LinkedHashSet<Cell>();
        var queue = new ArrayDeque<Cell>();
        remaining.remove(seed);
        queue.add(seed);
        while (!queue.isEmpty()) {
            Cell c = queue.remove();
            found.add(c);
            for (Dir dir : Dir.values()) {
                Cell adjacent = c.step(dir);
                if (remaining.remove(adjacent)) queue.add(adjacent);
            }
        }
        return found;
    }

    private SilverfishScan() {}
}
