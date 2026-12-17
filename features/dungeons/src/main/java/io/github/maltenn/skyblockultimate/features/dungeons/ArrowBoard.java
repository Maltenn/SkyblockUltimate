package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.FramedItem;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** Row-major, anchored at the top left of the occupied rectangle as seen from the front. */
record ArrowBoard(String layout, Map<Integer, FramedItem> arrows, Vec3 origin, Vec3 normal) {
    static final String ARROW = "minecraft:arrow";
    static final String START = "minecraft:lime_wool";
    static final String END = "minecraft:red_wool";
    static final Set<String> IDS = Set.of(ARROW, START, END);

    private record Wall(int x, int z, double plane) {
        double right(Vec3 block) {
            return z * block.x() - x * block.z();
        }
    }

    static Optional<ArrowBoard> read(List<FramedItem> frames, Optional<Vec3> player) {
        if (frames == null) return Optional.empty();
        var groups = new LinkedHashMap<Wall, List<FramedItem>>();
        for (var frame : frames) {
            if (frame == null || !IDS.contains(frame.item())) continue;
            var b = frame.block();
            if (b.x() != (int) b.x() || b.y() != (int) b.y() || b.z() != (int) b.z()) continue;
            Wall wall = switch (frame.facing()) {
                case "north" -> new Wall(0, -1, b.z());
                case "south" -> new Wall(0, 1, b.z());
                case "east" -> new Wall(1, 0, b.x());
                case "west" -> new Wall(-1, 0, b.x());
                default -> null;
            };
            if (wall != null) groups.computeIfAbsent(wall, ignored -> new ArrayList<>()).add(frame);
        }
        ArrowBoard best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (var entry : groups.entrySet()) {
            var group = entry.getValue();
            if (group.size() < 3 || group.size() > 25) continue;
            var board = assemble(entry.getKey(), group);
            if (board == null) continue;
            if (player == null || player.isEmpty()) return Optional.of(board);
            double distance = group.stream().mapToDouble(f -> f.block().distanceTo(player.get())).min().orElseThrow();
            if (best == null || distance < nearest) {
                best = board;
                nearest = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    private static ArrowBoard assemble(Wall wall, List<FramedItem> group) {
        double left = group.stream().mapToDouble(f -> wall.right(f.block())).min().orElseThrow();
        double top = group.stream().mapToDouble(f -> f.block().y()).max().orElseThrow();
        var arrows = new TreeMap<Integer, FramedItem>();
        char[] cells = new char[25];
        Arrays.fill(cells, '.');
        for (var frame : group) {
            int row = (int) (top - frame.block().y());
            int col = (int) (wall.right(frame.block()) - left);
            if (row >= 5 || col >= 5) return null;
            int i = 5 * row + col;
            if (cells[i] != '.') return null;
            if (ARROW.equals(frame.item())) {
                cells[i] = 'A';
                arrows.put(i, frame);
            } else cells[i] = START.equals(frame.item()) ? 'S' : 'E';
        }
        String layout = new String(cells);
        if (arrows.isEmpty() || !layout.contains("S") || !layout.contains("E")) return null;
        var origin = wall.x() == 0 ? new Vec3(left * wall.z(), top, wall.plane())
                : new Vec3(wall.plane(), top, -left * wall.x());
        return new ArrowBoard(layout, Collections.unmodifiableMap(arrows), origin, new Vec3(wall.x(), 0, wall.z()));
    }

    Vec3 labelPos(int row, int col) {
        return origin.add(.5 + col * normal.z() + .2 * normal.x(), .5 - row,
                .5 - col * normal.x() + .2 * normal.z());
    }
}
