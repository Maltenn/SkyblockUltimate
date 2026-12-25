package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class BoulderScan {
    static final String BUTTON = "minecraft:stone_button";
    static final Set<String> IDS = Set.of("minecraft:birch_planks", "minecraft:jungle_planks",
            BUTTON, "minecraft:chest", "minecraft:trapped_chest");
    static final int HORIZONTAL = 28;
    static final int VERTICAL = 4;
    /** From the middle of the last row to the chest. Source: Skyblocker Boulder.java. */
    static final int CHEST = 5;

    record Point(int x, int z) {
        Point add(int a, int b) { return new Point(x + a, z + b); }
        Point phase() { return new Point(Math.floorMod(x, 3), Math.floorMod(z, 3)); }
        int distance(Point other) { return Math.max(Math.abs(x - other.x), Math.abs(z - other.z)); }
        int along(int dx, int dz) { return dx * x + dz * z; }
    }

    // Remember world columns, not row numbers. A later chest can rotate or shift a tentative frame.
    record Memory(int y, Set<Point> layer, List<Coverage> reads, BoulderBoard frame) {
        static final Memory EMPTY = new Memory(0, Set.of(), List.of(), null);
    }
    /** @param missing the chunks that were not loaded: a scan finds nothing there, which is no empty floor */
    record Coverage(Point player, int radius, Set<Point> missing) {
        boolean covers(Point point) {
            return player.distance(point) <= radius && !missing.contains(new Point(point.x >> 4, point.z >> 4));
        }
    }
    record Read(Optional<BoulderBoard> board, String status, Memory memory) {}

    private static Point point(Vec3 pos) {
        return new Point((int) Math.floor(pos.x()), (int) Math.floor(pos.z()));
    }

    static Read read(List<BlockSeen> blocks, Vec3 player, Memory previous) {
        return read(blocks, player, previous, null, Set.of());
    }

    /** @param known the board of the identified room, or null to find it from the boxes and the chest */
    static Read read(List<BlockSeen> blocks, Vec3 player, Memory previous, BoulderBoard known, Set<Point> missing) {
        // Without the room its outline comes from the boxes, so all of them must be there.
        if (known == null && !missing.isEmpty()) return reading(previous);
        Point here = point(player);
        int py = (int) Math.floor(player.y());
        var planks = new HashSet<Vec3>();
        var chests = new ArrayList<Vec3>();
        boolean wide = false;
        for (var b : blocks) {
            if (b.holder() != BlockSeen.Holder.PLACED || !IDS.contains(b.block())) continue;
            Vec3 pos = b.position();
            if (point(pos).distance(here) > 12) wide = true;
            if (b.block().endsWith("_planks")) {
                if (known == null || onBoard(known, point(pos))) planks.add(pos);
            } else if (b.block().endsWith("chest")) {
                chests.add(pos);
            }
        }
        var layers = new TreeMap<Integer, Integer>();
        for (var pos : planks) {
            if (!planks.contains(pos.add(0, -1, 0)) && planks.contains(pos.add(0, 1, 0))) {
                layers.merge((int) pos.y(), 1, Integer::sum);
            }
        }
        if (layers.isEmpty()) return reading(previous);
        int y = Collections.max(layers.entrySet(), Map.Entry.comparingByValue()).getKey();
        if (y != previous.y || previous.reads.stream().noneMatch(read -> read.player.distance(here) <= 56)) {
            previous = Memory.EMPTY;
        }
        var coverage = new Coverage(here, wide && Math.abs(py - y) <= VERTICAL ? HORIZONTAL : 12, missing);
        var layer = new HashSet<>(previous.layer);
        layer.removeIf(coverage::covers);
        for (var pos : planks) if (pos.y() == y) layer.add(point(pos));
        var reads = new ArrayList<>(previous.reads);
        reads.remove(coverage);
        if (missing.isEmpty()) reads.removeIf(old -> old.player.distance(here) + old.radius <= coverage.radius);
        reads.add(coverage);
        // The tab can be open for the whole run. Keep unrelated rooms out of the hull.
        layer.removeIf(p -> here.distance(p) > HORIZONTAL + 21);
        reads.removeIf(old -> old.player.distance(here) > HORIZONTAL * 2 + 21);
        var memory = new Memory(y, Set.copyOf(layer), List.copyOf(reads), previous.frame);
        if (known != null) {
            var frame = known.on(y);
            long mask = 0;
            for (int i = 0; i < 49; i++) {
                Point centre = point(frame.cellCentre(i / 7, i % 7));
                int planksThere = 0;
                for (Point p : layer) if (p.distance(centre) <= 1) planksThere++;
                if (planksThere >= 7) mask |= 1L << i;
                else if (!covered(centre, reads)) return reading(memory);
            }
            return new Read(Optional.of(frame.with(mask)), "ready",
                    new Memory(y, memory.layer, memory.reads, frame));
        }
        Point phase = phase(layer);
        if (phase == null) return reading(memory);
        var counts = new HashMap<Point, Integer>();
        for (Point p : layer) {
            Point centre = p.add(1 - Math.floorMod(p.x - phase.x, 3), 1 - Math.floorMod(p.z - phase.z, 3));
            counts.merge(centre, 1, Integer::sum);
        }
        counts.values().removeIf(n -> n < 7);
        Set<Point> cells = counts.keySet();
        if (cells.isEmpty()) return reading(memory);
        chests.removeIf(pos -> pos.y() < y - 1 || pos.y() > y + 3);
        var frame = frame(cells, here, chests, y, previous.frame);
        if (frame == null) return reading(memory);
        // A clipped entrance view can fit a spurious board extending behind the
        // player. Wait for the far edge before trusting that tentative window.
        if (!frame.exact() && previous.frame == null && coverage.radius == 12
                && here.along(frame.dx(), frame.dz()) < point(frame.cellCentre(6, 3)).along(frame.dx(), frame.dz())) {
            return reading(memory);
        }
        memory = new Memory(y, memory.layer, memory.reads, frame);
        long mask = 0;
        for (int i = 0; i < 49; i++) {
            Point centre = point(frame.cellCentre(i / 7, i % 7));
            if (cells.contains(centre)) mask |= 1L << i;
            else if (!covered(centre, reads)) return reading(memory);
        }
        return new Read(Optional.of(frame.with(mask)), "ready", memory);
    }

    private static boolean onBoard(BoulderBoard board, Point p) {
        return point(board.cellCentre(3, 3)).distance(p) <= 10;
    }

    private static Read reading(Memory memory) {
        return new Read(Optional.empty(), "reading", memory);
    }

    private static boolean covered(Point cell, List<Coverage> reads) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Point p = cell.add(x, z);
                if (reads.stream().noneMatch(read -> read.covers(p))) return false;
            }
        }
        return true;
    }

    private static Point phase(Set<Point> layer) {
        var remaining = new HashSet<>(layer);
        var votes = new HashMap<Point, Integer>();
        var queue = new ArrayDeque<Point>();
        for (Point start : layer) {
            if (!remaining.remove(start)) continue;
            queue.add(start);
            int x = start.x;
            int z = start.z;
            int size = 0;
            while (!queue.isEmpty()) {
                Point p = queue.remove();
                size++;
                x = Math.min(x, p.x);
                z = Math.min(z, p.z);
                for (var step : BoulderSolver.Push.values()) {
                    Point neighbour = p.add(step.dr, step.dc);
                    if (remaining.remove(neighbour)) queue.add(neighbour);
                }
            }
            if (size % 9 == 0) votes.merge(new Point(x, z).phase(), 1, Integer::sum);
        }
        return votes.isEmpty() ? null : Collections.max(votes.entrySet(), Map.Entry.comparingByValue()).getKey();
    }

    private record Axis(int dx, int dz) {
        int depth(Point p) { return p.along(dx, dz); }
        int right(Point p) { return p.along(dz, -dx); }

        BoulderBoard board(int goal, int left, int y, boolean exact) {
            return new BoulderBoard(0, dx * (goal - 1) + dz * (left - 1),
                    dz * (goal - 1) - dx * (left - 1), dx, dz, y, exact);
        }
    }

    private static BoulderBoard frame(Set<Point> cells, Point here, List<Vec3> chests, int y, BoulderBoard old) {
        BoulderBoard fallback = null;
        int gap = 1;
        int best = Integer.MAX_VALUE;
        BoulderBoard anchored = null;
        for (Axis axis : List.of(new Axis(1, 0), new Axis(-1, 0), new Axis(0, 1), new Axis(0, -1))) {
            var depth = cells.stream().mapToInt(axis::depth).summaryStatistics();
            var width = cells.stream().mapToInt(axis::right).summaryStatistics();
            int goal = depth.getMin();
            int left = width.getMin();
            int span = width.getMax() - left;
            if (span > 18 || depth.getMax() - goal > 18) return null;
            for (Vec3 pos : chests) {
                Point chest = point(pos);
                int mid = axis.right(chest);
                int distance = goal - axis.depth(chest);
                if (distance < CHEST || distance >= best || (mid - left) % 3 != 0
                        || mid - 9 > left || mid + 9 < width.getMax()) continue;
                // Snap the first cell centre to the lattice just inside the chest.
                int edge = depth.getMax() - goal == 18 ? goal : goal - 3 * ((distance - CHEST) / 3);
                if (depth.getMax() - edge > 18) continue;
                anchored = axis.board(edge, mid - 9, y, true);
                best = distance;
            }
            int outside = axis.depth(here) - depth.getMax();
            if (outside > gap) {
                gap = outside;
                fallback = axis.board(goal, left - 3 * ((18 - span) / 6), y,
                        span == 18 && depth.getMax() - goal == 18);
            }
        }
        if (anchored != null) return anchored;
        if (old != null) {
            Axis axis = new Axis(old.dx(), old.dz());
            Point origin = point(old.cellCentre(0, 0));
            if (cells.stream().allMatch(p -> axis.depth(p) >= axis.depth(origin)
                    && axis.depth(p) <= axis.depth(origin) + 18 && Math.abs(axis.right(p)
                    - axis.right(origin) - 9) <= 9) && (old.exact() || fallback == null || !fallback.exact())) {
                return old;
            }
        }
        return fallback;
    }
}
