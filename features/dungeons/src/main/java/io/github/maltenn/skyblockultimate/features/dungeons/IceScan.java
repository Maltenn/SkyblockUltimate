package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.function.Function;

/** Positions include y, so a horizontal flood never joins two levels. */
record IceScan(Vec3 player) {
    static final String ICE = "minecraft:ice";
    static final String PACKED = "minecraft:packed_ice";

    static boolean floor(BlockSeen b) {
        return b != null && b.holder() == BlockSeen.Holder.PLACED
                && (ICE.equals(b.block()) || PACKED.equals(b.block()));
    }

    /** The three squares of the known room: their first corner, size and ice height. Source: Odin IceFillSolver.kt. */
    private static final int[][] SQUARES = {{14, 7, 3, 69}, {13, 12, 5, 70}, {12, 19, 7, 71}};

    /** Reads the squares where the room has them, with the way in and out. A square not loaded yet is left out. */
    static List<IceBoard> read(List<BlockSeen> placed, Function<Vec3, Optional<String>> above, boolean aboveAvailable,
            RoomFrame frame) {
        var ice = new HashMap<Vec3, String>();
        for (var block : placed) if (floor(block)) ice.put(block.position(), block.block());
        var boards = new ArrayList<IceBoard>();
        for (int[] square : SQUARES) {
            int n = square[2];
            var a = PuzzleRoom.world(frame, square[0], square[3], square[1]);
            var b = PuzzleRoom.world(frame, square[0] + n - 1, square[3], square[1] + n - 1);
            int x = (int) Math.min(a.x(), b.x()), z = (int) Math.min(a.z(), b.z());
            var patch = new HashMap<Vec3, String>();
            for (int i = 0; i < n * n; i++) {
                var p = new Vec3(x + i % n, a.y(), z + i / n);
                if (ice.containsKey(p)) patch.put(p, ice.get(p));
            }
            var in = PuzzleRoom.world(frame, 15, square[3], square[1]);
            var out = PuzzleRoom.world(frame, 15, square[3], square[1] + n - 1);
            // Every way crosses all rows from the way in to the way out, so an empty one has not come yet.
            boolean alongX = in.z() == out.z();
            long rows = patch.keySet().stream().mapToDouble(alongX ? Vec3::x : Vec3::z).distinct().count();
            if (rows < n || patch.size() * 2 < n * n) continue;
            boards.add(board(n, (int) a.y(), x, z, patch, above, aboveAvailable)
                    .oriented(new Cell((int) in.x() - x, (int) in.z() - z), new Cell((int) out.x() - x, (int) out.z() - z)));
        }
        return boards;
    }

    List<IceBoard> read(List<BlockSeen> placed, Function<Vec3, Optional<String>> above, boolean aboveAvailable) {
        if (placed == null) return List.of();
        var remaining = new LinkedHashMap<Vec3, String>();
        for (var block : placed) {
            if (!floor(block)) continue;
            var p = block.position();
            if (p != null && p.x() == (int) p.x() && p.y() == (int) p.y() && p.z() == (int) p.z()) {
                remaining.put(p, block.block());
            }
        }
        var boards = new ArrayList<IceBoard>();
        while (!remaining.isEmpty()) {
            var seed = remaining.firstEntry().getKey();
            var patch = new HashMap<Vec3, String>();
            var queue = new ArrayDeque<Vec3>();
            queue.add(seed);
            int x = (int) seed.x(), z = (int) seed.z(), maxX = x, maxZ = z;
            while (!queue.isEmpty()) {
                var p = queue.remove();
                String id = remaining.remove(p);
                if (id == null) continue;
                patch.put(p, id);
                x = Math.min(x, (int) p.x());
                z = Math.min(z, (int) p.z());
                maxX = Math.max(maxX, (int) p.x());
                maxZ = Math.max(maxZ, (int) p.z());
                queue.add(p.add(1, 0, 0));
                queue.add(p.add(-1, 0, 0));
                queue.add(p.add(0, 0, 1));
                queue.add(p.add(0, 0, -1));
            }
            int n = maxX - x + 1;
            if ((n != 3 && n != 5 && n != 7) || maxZ - z + 1 != n || patch.size() * 2 < n * n) continue;
            boards.add(board(n, (int) seed.y(), x, z, patch, above, aboveAvailable));
        }
        boards.sort(Comparator.comparingInt(IceBoard::y));
        return boards.stream().map(b -> orient(b, boards)).toList();
    }

    private static IceBoard board(int n, int y, int x, int z, Map<Vec3, String> patch,
            Function<Vec3, Optional<String>> above, boolean aboveAvailable) {
        var tiles = new ArrayList<Tile>();
        boolean known = aboveAvailable && above != null;
        for (int i = 0; i < n * n; i++) {
            var p = new Vec3(x + i % n, y, z + i / n);
            String id = patch.get(p);
            if (id == null) {
                tiles.add(Tile.BLOCKED);
                continue;
            }
            var top = aboveAvailable && above != null ? above.apply(p) : Optional.<String>empty();
            String upper = top == null ? null : top.orElse(null);
            if (upper == null) known = false;
            tiles.add(upper != null && !"minecraft:air".equals(upper) ? Tile.BLOCKED
                    : PACKED.equals(id) ? Tile.WALKED : Tile.FREE);
        }
        return new IceBoard(n, y, x, z, tiles, Axis.Z.edge(n, 0), Axis.Z.edge(n, n - 1), known);
    }

    private IceBoard orient(IceBoard b, List<IceBoard> boards) {
        int n = b.n();
        for (var other : boards) {
            int dy = other.y() - b.y();
            if (dy == 0 || dy != other.number() - b.number()) continue;
            int dx = other.x() + other.number() - b.x() - b.number();
            int dz = other.z() + other.number() - b.z() - b.number();
            if ((dx == 0) == (dz == 0)) continue;
            Axis axis = dx == 0 ? Axis.Z : Axis.X;
            int start = (dx + dz) * dy > 0 ? 0 : n - 1;
            return b.oriented(axis.edge(n, start), axis.edge(n, n - 1 - start));
        }

        int first = b.tiles().indexOf(Tile.WALKED);
        Vec3 walked = first < 0 ? null : b.centre(new Cell(first % n, first / n));
        double best = Double.POSITIVE_INFINITY, tie = Double.POSITIVE_INFINITY;
        IceBoard result = b;
        for (var axis : Axis.values()) {
            for (int side : new int[]{0, n - 1}) {
                var start = axis.edge(n, side);
                var end = axis.edge(n, n - 1 - side);
                if (b.tile(start) == Tile.BLOCKED || b.tile(end) == Tile.BLOCKED) continue;
                double distance = player == null ? 0 : b.centre(start).distanceTo(player);
                double prior = walked == null ? 0 : b.centre(start).distanceTo(walked);
                if (distance < best || distance == best && prior < tie) {
                    result = b.oriented(start, end);
                    best = distance;
                    tie = prior;
                }
            }
        }
        return result;
    }
}
