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
            var tiles = new ArrayList<Tile>();
            boolean known = aboveAvailable && above != null;
            for (int i = 0; i < n * n; i++) {
                var p = new Vec3(x + i % n, seed.y(), z + i / n);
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
            boards.add(new IceBoard(n, (int) seed.y(), x, z, tiles,
                    Axis.Z.edge(n, 0), Axis.Z.edge(n, n - 1), known));
        }
        boards.sort(Comparator.comparingInt(IceBoard::y));
        return boards.stream().map(b -> orient(b, boards)).toList();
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
