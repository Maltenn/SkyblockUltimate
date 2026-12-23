package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

final class PaneBoard {
    record Cell(int slot, int row, int column, boolean lit) {
        long bit() {
            return 1L << slot;
        }
    }

    record Board(List<Cell> cells, int lit, int total) {
        int unlit() {
            return total - lit;
        }

        long litMask() {
            long mask = 0;
            for (Cell cell : cells) if (cell.lit()) mask |= cell.bit();
            return mask;
        }

        long slots() {
            long mask = 0;
            for (Cell cell : cells) mask |= cell.bit();
            return mask;
        }

        long cross(Cell center) {
            long mask = 0;
            for (Cell cell : cells) {
                int distance = Math.abs(cell.row() - center.row()) + Math.abs(cell.column() - center.column());
                if (distance <= 1) mask |= cell.bit();
            }
            return mask;
        }
    }

    private static final TitleMatch TITLE = new TitleMatch(PanesPatterns.TITLE);

    private PaneBoard() {}

    static boolean matches(Menu menu) {
        return TITLE.test(menu.title());
    }

    static Optional<Board> read(Menu menu) {
        if (!matches(menu)) return Optional.empty();
        var cells = new ArrayList<Cell>();
        int lit = 0;
        for (var item : TerminalMenu.inner(menu)) {
            if (item.count() < 1) continue;
            boolean lime = item.itemId().equals("minecraft:lime_stained_glass_pane");
            if (!lime && !item.itemId().equals("minecraft:red_stained_glass_pane")) continue;
            int slot = item.slot();
            boolean done = lime || item.glint();
            cells.add(new Cell(slot, slot / 9, slot % 9, done));
            if (done) lit++;
        }
        if (cells.isEmpty()) return Optional.empty();
        cells.sort(Comparator.comparingInt(Cell::slot));
        return Optional.of(new Board(List.copyOf(cells), lit, cells.size()));
    }
}
