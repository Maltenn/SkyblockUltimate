package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the players' names of the side strip go ({@link TabStrip}). Pure: widths in, places out. Everybody the
 * list counts is either a cell here or in {@link Crowd#more()}.
 */
final class TabNames {
    /** Between two columns of names. */
    static final int COLUMN_GAP = 9;
    /** Between two names that follow each other in a line. */
    private static final int WORD_GAP = 8;
    /** A mark behind the last name for those without room or without a row: "+5 more". */
    static final int MORE = -1;

    private TabNames() {
    }

    /** How the names stand under and beside the sections. {@link #UNDER} is the design; the others are samples. */
    enum Way {
        /** In columns as wide as their names, over the strip's whole width, under the sections. */
        UNDER,
        /** In columns of their own to the right of the sections. */
        BESIDE,
        /** One after the other like words in a text, under the sections. */
        FLOW
    }

    /** One name: which of the players, or {@link #MORE}; its place from the block's corner. */
    record Cell(int player, float x, int row, float width) {
    }

    /** The names of one list. {@code more} is how many it counts beyond the names shown. */
    record Crowd(List<Cell> cells, int rows, float width, int more) {
        int shown() {
            return (int) cells.stream().filter(cell -> cell.player() != MORE).count();
        }
    }

    /**
     * The names in as few rows as this width allows, or as many names as fit into {@code maxRows} with the rest
     * counted behind them. Null when there is no room even for the count.
     *
     * @param widths how wide each name is
     * @param unseen how many the list counts without sending a row for them (Hypixel's number runs ahead of its rows)
     * @param maxColumns the most columns of names
     * @param more how wide "+12 more" is
     */
    static Crowd place(Way way, float[] widths, int unseen, float room, int maxRows, int maxColumns, float more) {
        if (maxRows < 1 || widths.length == 0 && unseen == 0) {
            return null;
        }
        for (int shown = widths.length; shown >= 0; shown--) {
            int left = widths.length - shown + Math.max(0, unseen);
            int items = shown + (left > 0 ? 1 : 0);
            Crowd crowd = items == 0 ? null : way == Way.FLOW ? flow(widths, shown, left, room, maxRows, more)
                    : columns(widths, shown, left, room, maxRows, maxColumns, more);
            if (crowd != null) {
                return crowd;
            }
        }
        return null;
    }

    private static float width(float[] widths, int shown, int item, float more) {
        return item < shown ? widths[item] : more;
    }

    /** Down and then across, like the list Hypixel sends: the first names stay together at the left. */
    private static Crowd columns(float[] widths, int shown, int left, float room, int maxRows, int maxColumns, float more) {
        int items = shown + (left > 0 ? 1 : 0);
        float all = 0;
        for (int i = 0; i < items; i++) {
            all += width(widths, shown, i, more) + COLUMN_GAP;
        }
        int most = Math.min(maxRows, items);
        // With somebody left out there is nothing to gain from fewer rows.
        int least = shown < widths.length ? most : Math.max(Math.ceilDiv(items, maxColumns), (int) (all / (room + COLUMN_GAP)));
        for (int rows = least; rows <= most; rows++) {
            int columns = Math.ceilDiv(items, rows);
            if (columns > maxColumns) {
                return null;
            }
            float[] wide = new float[columns];
            float sum = (columns - 1) * COLUMN_GAP;
            for (int i = 0; i < items; i++) {
                float each = width(widths, shown, i, more);
                if (each > wide[i / rows]) {
                    sum += each - wide[i / rows];
                    wide[i / rows] = each;
                }
            }
            if (sum > room) {
                continue;
            }
            List<Cell> cells = new ArrayList<>(items);
            float x = 0;
            for (int i = 0; i < items; i++) {
                if (i > 0 && i % rows == 0) {
                    x += wide[i / rows - 1] + COLUMN_GAP;
                }
                cells.add(new Cell(i < shown ? i : MORE, x, i % rows, wide[i / rows]));
            }
            return new Crowd(cells, rows, sum, left);
        }
        return null;
    }

    private static Crowd flow(float[] widths, int shown, int left, float room, int maxRows, float more) {
        int items = shown + (left > 0 ? 1 : 0);
        List<Cell> cells = new ArrayList<>(items);
        float x = 0;
        float wide = 0;
        int row = 0;
        for (int i = 0; i < items; i++) {
            float each = width(widths, shown, i, more);
            if (x > 0 && x + each > room) {
                x = 0;
                row++;
            }
            if (row >= maxRows || each > room) {
                return null;
            }
            cells.add(new Cell(i < shown ? i : MORE, x, row, each));
            wide = Math.max(wide, x + each);
            x += each + WORD_GAP;
        }
        return new Crowd(cells, row + 1, wide, left);
    }

    /** The same names spread over a wider block: the columns move apart, up to a point where they still read as one list. */
    static Crowd spread(Crowd crowd, float room) {
        List<Float> starts = crowd.cells().stream().map(Cell::x).distinct().sorted().toList();
        if (starts.size() < 2) {
            return crowd;
        }
        float each = Math.min(24, (float) Math.floor((room - crowd.width()) / (starts.size() - 1)));
        if (each <= 0) {
            return crowd;
        }
        List<Cell> cells = crowd.cells().stream()
                .map(cell -> new Cell(cell.player(), cell.x() + each * starts.indexOf(cell.x()), cell.row(), cell.width()))
                .toList();
        return new Crowd(cells, crowd.rows(), crowd.width() + each * (starts.size() - 1), crowd.more());
    }
}
