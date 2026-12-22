package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.*;

/** Wait out the window before naming a room, allowing either observation to arrive first. */
final class MapPuzzleLinks {
    record Board(List<PuzzleEntry> rows) {}
    static final ValueKey<Board> BOARD = ValueKey.of("dungeon.map_board", Board.class);
    private static final long WINDOW = 3000;
    private record Result(long time, String name, boolean failed) {}
    private record Change(long time, int tile, boolean failed) {}
    private final List<Result> results = new ArrayList<>();
    private final List<Change> changes = new ArrayList<>();
    private final Set<Result> checked = new HashSet<>();
    private final Map<String, PuzzleEntry.State> previous = new HashMap<>();
    private final Map<Integer, String> labels = new HashMap<>();
    private Board last;

    void tab(Board board, long now) {
        if (board == null || board == last) return;
        last = board;
        for (var row : board.rows()) {
            var before = previous.put(row.key(), row.state());
            if (before != null && before != row.state() && row.state().finished() && !row.name().equals("???"))
                results.add(new Result(now, row.name(), row.state() == PuzzleEntry.State.FAILED));
        }
    }

    void changed(MapRoom room, long now) {
        if (room.kind() == MapColors.Kind.PUZZLE && room.state() != MapColors.State.DISCOVERED)
            changes.add(new Change(now, room.first(), room.state() == MapColors.State.FAILED));
    }

    boolean resolve(long now) {
        if (results.isEmpty() && changes.isEmpty()) return false;
        boolean updated = false;
        for (var result : results) {
            if (now <= result.time + WINDOW || !checked.add(result) || labels.containsValue(result.name)) continue;
            Change only = null;
            for (var change : changes) {
                if (Math.abs(change.time - result.time) > WINDOW) continue;
                if (only != null && only.tile != change.tile) {
                    only = null;
                    break;
                }
                only = change;
            }
            if (only == null || only.failed != result.failed || labels.containsKey(only.tile)) continue;
            long time = only.time;
            if (results.stream().filter(r -> Math.abs(r.time - time) <= WINDOW).count() == 1) {
                labels.put(only.tile, result.name);
                updated = true;
            }
        }
        checked.removeIf(r -> now > r.time + 3 * WINDOW);
        results.removeIf(r -> now > r.time + 3 * WINDOW);
        changes.removeIf(c -> now > c.time + 2 * WINDOW);
        return updated;
    }

    boolean hasLabels() { return !labels.isEmpty(); }
    String name(int tile) { return labels.getOrDefault(tile, ""); }
}
