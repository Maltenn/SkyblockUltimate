package io.github.maltenn.skyblockultimate.core.ui.board;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Everything the game's F3 screen says, sorted into {@link Board}s, and where those stand (docs/design/f3.md).
 * The game and other mods hand over groups of named facts and loose lines; most lines are "Name: value" too.
 */
public final class DebugSheet {
    /** Space between two boards, in the boards' own pixels. */
    public static final float GAP = 5;

    private static final Pattern NAMED = Pattern.compile("^\\s*([^:\\[\\]]{1,28}):\\s+(\\S.*?)\\s*$");
    private static final Pattern KEY = Pattern.compile("\\[([^\\[\\]]+)]\\s*([^;\\[\\]]+?)(?:\\s+(visible|hidden))?\\s*(?:;|$)");
    private static final Pattern EDIT = Pattern.compile("^\\s*To edit: press \\[([^\\[\\]]+)]\\s*$");

    private DebugSheet() {
    }

    /** A named fact. {@code argb} is its value's colour, 0 for the board's own. */
    public record Fact(String name, String value, int argb) {
    }

    /** One group as the game has it; {@code title} is empty where it has none. */
    public record Group(String title, List<Fact> facts, List<String> lines) {
        public Group {
            facts = List.copyOf(facts);
            lines = List.copyOf(lines);
        }
    }

    /** The group as a board. {@code text} and {@code quiet} colour values and loose lines. */
    public static Board board(Group group, int tint, int text, int quiet) {
        String title = group.title().strip();
        List<Board.Row> rows = new ArrayList<>();
        for (Fact fact : group.facts()) {
            rows.add(value(fact.name().strip(), fact.value().strip(), fact.argb() == 0 ? text : fact.argb()));
        }
        for (String raw : group.lines()) {
            String line = raw == null ? "" : raw.strip();
            if (line.isEmpty()) {
                continue;
            }
            Matcher named = NAMED.matcher(line);
            if (named.matches()) {
                rows.add(value(named.group(1).strip(), named.group(2), text));
            } else if (title.isEmpty() && rows.isEmpty() && group.lines().size() > 1) {
                title = line; // a mod without a group of its own starts with its name
            } else {
                rows.add(new Board.Line(List.of(new Board.Run(line, quiet)), null, false));
            }
        }
        return new Board(null, title.isEmpty() ? null : title, null, null, tint, rows);
    }

    /** The game's help lines as one row per key: "Profiler ... F3+1". */
    public static Board keys(String title, List<String> lines, String edit, int tint, int text, int quiet, int on) {
        List<Board.Row> rows = new ArrayList<>();
        for (String line : lines) {
            Matcher editing = EDIT.matcher(line);
            if (editing.matches()) {
                rows.add(value(edit, editing.group(1), text));
                continue;
            }
            Matcher key = KEY.matcher(line);
            boolean any = false;
            while (key.find()) {
                any = true;
                rows.add(value(key.group(2).strip(), key.group(1), "visible".equals(key.group(3)) ? on : text));
            }
            if (!any && !line.isBlank()) {
                rows.add(new Board.Line(List.of(new Board.Run(line.strip(), quiet)), null, false));
            }
        }
        return new Board(null, title, null, null, tint, rows);
    }

    private static Board.Value value(String name, String value, int argb) {
        return new Board.Value(name, value, argb, null, false);
    }

    /** A board to place: its size, and the side it belongs on (-1 left, 1 right, 0 either). */
    public record Size(float width, float height, int side) {
    }

    /** The top left corner of one board. */
    public record Spot(float x, float y) {
    }

    /**
     * Places boards in columns from both edges of the screen inwards, each side's first column first, and never one
     * over another. {@code below} is how much of the left column's top is taken, and {@code beside} how wide that is.
     * The left columns end at {@code leftBottom}, and each side has at most {@code most} of them.
     *
     * @return a spot for each, or null when they do not all fit
     */
    public static List<Spot> place(List<Size> sizes, float width, float height, float margin, float below, float beside,
            float leftBottom, int most) {
        List<Column> left = new ArrayList<>(List.of(new Column(below > margin ? below : margin, below > margin ? beside : 0)));
        List<Column> right = new ArrayList<>(List.of(new Column(margin, 0)));
        int[] columns = new int[sizes.size()];
        float[] tops = new float[sizes.size()];
        for (int i = 0; i < sizes.size(); i++) {
            Size size = sizes.get(i);
            if (margin + size.height() > height - margin) {
                return null;
            }
            int side = size.side() != 0 ? size.side() : left.getLast().y <= right.getLast().y ? -1 : 1;
            List<Column> own = side < 0 ? left : right;
            Column at = room(own, size, own == left ? leftBottom : height - margin);
            if (at == null) {
                List<Column> other = side < 0 ? right : left;
                at = room(other, size, other == left ? leftBottom : height - margin);
                if (at != null) {
                    own = other;
                } else {
                    if (own == left && margin + size.height() > leftBottom) {
                        own = right;
                    }
                    if (own.size() == most) {
                        return null;
                    }
                    at = new Column(margin, 0);
                    own.add(at);
                }
            }
            columns[i] = own == left ? own.indexOf(at) : -1 - own.indexOf(at);
            tops[i] = at.y;
            at.y += size.height() + GAP;
            at.width = Math.max(at.width, size.width());
        }
        float x = margin;
        for (Column column : left) {
            column.x = x;
            x += column.width + GAP;
        }
        float edge = width - margin;
        for (Column column : right) {
            column.x = edge;
            edge -= column.width + GAP;
        }
        if (x > edge + GAP) {
            return null;
        }
        List<Spot> out = new ArrayList<>(sizes.size());
        for (int i = 0; i < sizes.size(); i++) {
            out.add(columns[i] >= 0 ? new Spot(left.get(columns[i]).x, tops[i])
                    : new Spot(right.get(-1 - columns[i]).x - sizes.get(i).width(), tops[i]));
        }
        return out;
    }

    private static Column room(List<Column> columns, Size size, float bottom) {
        for (Column column : columns) {
            if (column.y + size.height() <= bottom) {
                return column;
            }
        }
        return null;
    }

    /** One column while it fills; identity decides which it is. */
    private static final class Column {
        private float x;
        private float y;
        private float width;

        private Column(float y, float width) {
            this.y = y;
            this.width = width;
        }
    }
}
