package io.github.maltenn.skyblockultimate.core.ui.board;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which scoreboard lines the player wants, and in which order. A line is known by the server's word for it
 * ("Purse"); a heading takes the lines under it along, and lines without a word share {@link #OTHER}.
 * A line the player never chose about shows where the server puts it.
 *
 * @param shown by word, in the player's order
 * @param ordered whether the player moved a line; until then the server's order stays
 */
public record BoardLines(Map<String, Boolean> shown, boolean ordered) {
    public static final String PLACE = "Location";
    public static final String WHEN = "Date and time";
    public static final String OTHER = "Other lines";
    private static final int MOST = 60;

    public BoardLines {
        shown = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(shown));
    }

    /** Reads {@code #Purse;-Bits}: a minus hides, a leading {@code #} means the order counts. */
    public static BoardLines parse(String text) {
        boolean ordered = text.startsWith("#");
        var shown = new LinkedHashMap<String, Boolean>();
        for (String part : text.substring(ordered ? 1 : 0).split(";")) {
            boolean hidden = part.startsWith("-");
            String word = hidden ? part.substring(1) : part;
            if (!word.isBlank() && shown.size() < MOST) shown.put(word, !hidden);
        }
        return new BoardLines(shown, ordered);
    }

    public String save() {
        var parts = new ArrayList<String>();
        shown.forEach((word, on) -> parts.add(on ? word : "-" + word));
        return (ordered ? "#" : "") + String.join(";", parts);
    }

    private static String word(String text) {
        String word = text.replace(';', ' ').strip();
        return word.startsWith("-") || word.startsWith("#") ? word.substring(1).strip() : word;
    }

    private record Block(String word, List<Board.Row> rows) {}

    private static List<Block> blocks(Board board) {
        var blocks = new ArrayList<Block>();
        boolean heading = false;
        for (Board.Row row : board.rows()) {
            String word = switch (row) {
                case Board.Value v -> word(v.label());
                case Board.Heading h -> word(h.word());
                case Board.Line l -> heading && !l.gap() ? null : OTHER;
            };
            if (row instanceof Board.Heading) heading = true;
            else if (word != null) heading = false;
            if (word == null) blocks.getLast().rows().add(row);
            else blocks.add(new Block(word, new ArrayList<>(List.of(row))));
        }
        return blocks;
    }

    /** The words of this board with what each says now, top to bottom. */
    public static Map<String, String> words(Board board) {
        var words = new LinkedHashMap<String, String>();
        if (board.place() != null) words.put(PLACE, board.place());
        if (board.when() != null) words.put(WHEN, board.when());
        for (Block block : blocks(board)) {
            Board.Row said = block.rows().getLast();
            words.putIfAbsent(block.word(), switch (said) {
                case Board.Value v -> v.value();
                case Board.Heading h -> "";
                case Board.Line l -> l.text().strip();
            });
        }
        return words;
    }

    private boolean shows(String word) {
        return shown.getOrDefault(word, true);
    }

    /** The board as the player wants it. */
    public Board apply(Board board) {
        if (shown.isEmpty()) return board;
        var kept = new ArrayList<Block>();
        for (Block block : blocks(board)) if (shows(block.word())) kept.add(block);
        if (ordered) kept = sorted(kept);
        var rows = new ArrayList<Board.Row>();
        kept.forEach(block -> rows.addAll(block.rows()));
        return new Board(board.title(), shows(PLACE) ? board.place() : null, shows(PLACE) ? board.icon() : null,
                shows(WHEN) ? board.when() : null, board.tint(), rows);
    }

    /** By the player's order. A word that is not in it stays behind the line the server puts it after. */
    private ArrayList<Block> sorted(List<Block> blocks) {
        var order = new ArrayList<>(shown.keySet());
        record Placed(int at, Block block) {}
        var placed = new ArrayList<Placed>();
        int last = -1;
        for (Block block : blocks) {
            int at = order.indexOf(block.word());
            if (at >= 0) last = at;
            placed.add(new Placed(last, block));
        }
        placed.sort(java.util.Comparator.comparingInt(Placed::at));
        var out = new ArrayList<Block>();
        placed.forEach(p -> out.add(p.block()));
        return out;
    }
}
