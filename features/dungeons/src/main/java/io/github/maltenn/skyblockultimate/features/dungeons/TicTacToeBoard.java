package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Cell.*;

import io.github.maltenn.skyblockultimate.api.world.MapFrame;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Cell;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Geometry and picture counts only. The caller owns picture identity across scans. */
final class TicTacToeBoard {
    private static final List<String> NAMES = List.of("top_left", "top", "top_right", "left", "center",
            "right", "bottom_left", "bottom", "bottom_right");

    enum Turn { YOUR_MOVE, WAITING, UNKNOWN }

    record Read(List<Cell> cells, List<Vec3> blocks, Turn turn, Optional<String> ai) {
        String name(int index) {
            return NAMES.get(index);
        }

        Vec3 center() {
            return blocks.get(4);
        }
    }

    static Optional<Read> read(List<MapFrame> frames, List<Vec3> buttons, Optional<Vec3> player) {
        return read(frames, buttons, player, Map.of());
    }

    static Optional<Read> read(List<MapFrame> frames, List<Vec3> buttons, Optional<Vec3> player,
            Map<Vec3, String> known) {
        if (frames.isEmpty() || frames.size() + buttons.size() < 9) {
            return Optional.empty();
        }
        var pictures = new HashMap<Vec3, String>();
        var remaining = new LinkedHashSet<>(buttons);
        for (var frame : frames) {
            pictures.put(frame.block(), frame.picture());
            remaining.add(frame.block());
        }
        List<Vec3> nearest = List.of();
        double distance = Double.MAX_VALUE;
        while (!remaining.isEmpty()) {
            var cluster = new ArrayList<Vec3>();
            cluster.add(remaining.removeFirst());
            for (int i = 0; i < cluster.size(); i++) {
                Vec3 point = cluster.get(i);
                var iterator = remaining.iterator();
                while (iterator.hasNext()) {
                    Vec3 other = iterator.next();
                    if (point.distanceTo(other) <= 2) {
                        cluster.add(other);
                        iterator.remove();
                    }
                }
            }
            if (cluster.size() != 9 || cluster.stream().noneMatch(pictures::containsKey)) {
                continue;
            }
            var blocks = ordered(cluster, player);
            if (!blocks.isEmpty()) {
                double d = player.map(p -> p.distanceTo(blocks.get(4).add(0.5, 0.5, 0.5))).orElse(0.0);
                if (d < distance) {
                    nearest = blocks;
                    distance = d;
                }
            }
        }
        return nearest.isEmpty() ? Optional.empty()
                : Optional.of(classify(nearest, pictures, known.get(nearest.get(4))));
    }

    private static List<Vec3> ordered(List<Vec3> cluster, Optional<Vec3> player) {
        Vec3 first = cluster.getFirst();
        boolean fixedX = cluster.stream().allMatch(p -> p.x() == first.x());
        if (!fixedX && !cluster.stream().allMatch(p -> p.z() == first.z())) {
            return List.of();
        }
        double top = cluster.stream().mapToDouble(Vec3::y).max().orElseThrow();
        double low = cluster.stream().mapToDouble(p -> fixedX ? p.z() : p.x()).min().orElseThrow();
        // Looking east, right is south (+Z). Looking north, right is east (+X).
        boolean ascending = player.map(p -> fixedX ? p.x() < first.x() + 0.5 : p.z() > first.z() + 0.5)
                .orElse(true);
        var blocks = new ArrayList<Vec3>();
        for (int i = 0; i < 9; i++) {
            double h = low + (ascending ? i % 3 : 2 - i % 3);
            double y = top - i / 3;
            Vec3 block = fixedX ? new Vec3(first.x(), y, h) : new Vec3(h, y, first.z());
            if (!cluster.contains(block)) {
                return List.of();
            }
            blocks.add(block);
        }
        return List.copyOf(blocks);
    }

    private static Read classify(List<Vec3> blocks, Map<Vec3, String> pictures, String known) {
        var counts = new HashMap<String, Integer>();
        for (Vec3 block : blocks) {
            if (pictures.containsKey(block)) {
                counts.merge(pictures.get(block), 1, Integer::sum);
            }
        }
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        Turn turn = Turn.UNKNOWN;
        String ai = known;
        if (counts.size() <= 2) {
            for (var entry : counts.entrySet()) {
                int lead = 2 * entry.getValue() - total;
                if ((known == null || known.equals(entry.getKey())) && (lead == 0 || lead == 1)) {
                    turn = lead == 1 ? Turn.YOUR_MOVE : Turn.WAITING;
                    if (lead == 1) {
                        ai = entry.getKey();
                    }
                }
            }
        }
        // An equal first observation tells us whose turn it is, but not which side owns a line.
        if (ai == null || turn == Turn.UNKNOWN) {
            return new Read(List.of(), blocks, turn, Optional.ofNullable(known));
        }
        String theirs = ai;
        var cells = blocks.stream().map(p -> !pictures.containsKey(p) ? EMPTY
                : theirs.equals(pictures.get(p)) ? THEIRS : MINE).toList();
        return new Read(cells, blocks, turn, Optional.of(ai));
    }
}
