package io.github.maltenn.skyblockultimate.core.ui.board;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which scoreboard lines the player wants, and in which order. A line is known by the server's word for it
 * ("Purse"); a heading takes the lines under it along, and lines without a word share {@link #OTHER}.
 * A line the player never chose about shows where the server puts it.
 *
 * @param shown by word, in the player's order
 * @param ordered whether the player moved a line; until then the server's order stays
 * @param moved the lines the player moved; the others keep the server's places. Empty in an order saved before this was kept
 */
public record BoardLines(Map<String, Boolean> shown, boolean ordered, Set<String> moved) {
    public static final String PLACE = "Location";
    public static final String WHEN = "Date and time";
    public static final String OTHER = "Other lines";
    /** Above what the editor can list: what is hidden at its end has to stay hidden. */
    private static final int MOST = 300;

    public BoardLines {
        shown = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(shown));
        moved = Set.copyOf(moved);
    }

    public BoardLines(Map<String, Boolean> shown, boolean ordered) {
        this(shown, ordered, Set.of());
    }

    /** Reads {@code #Purse;-Bits}: a minus hides, a leading {@code #} means the order counts, a plus is a moved line. */
    public static BoardLines parse(String text) {
        boolean ordered = text.startsWith("#");
        var shown = new LinkedHashMap<String, Boolean>();
        var moved = new java.util.HashSet<String>();
        for (String entry : text.substring(ordered ? 1 : 0).split(";")) {
            boolean placed = ordered && entry.startsWith("+");
            String part = placed ? entry.substring(1) : entry;
            boolean hidden = part.startsWith("-");
            String word = hidden ? part.substring(1) : part;
            if (!word.isBlank() && shown.size() < MOST) {
                shown.put(word, !hidden);
                if (placed) moved.add(word);
            }
        }
        return new BoardLines(shown, ordered, moved);
    }

    public String save() {
        var parts = new ArrayList<String>();
        shown.forEach((word, on) -> parts.add((moved.contains(word) ? "+" : "") + (on ? word : "-" + word)));
        return (ordered ? "#" : "") + String.join(";", parts);
    }

    private static String word(String text) {
        String word = text.replace(';', ' ').strip();
        return word.startsWith("-") || word.startsWith("#") || word.startsWith("+") ? word.substring(1).strip() : word;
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

    /**
     * Adds what a board says to what was seen before, with a new line behind the one the server puts it after, so
     * the editor lists lines in the order of the scoreboard and not in the order they turned up.
     */
    public static void see(LinkedHashMap<String, String> seen, Board board, int most) {
        var words = words(board);
        if (seen.keySet().containsAll(words.keySet())) {
            words.forEach(seen::put);
            return;
        }
        var order = new ArrayList<>(seen.keySet());
        int at = 0;
        for (String word : words.keySet()) {
            int known = order.indexOf(word);
            if (known >= 0) at = known + 1;
            else if (order.size() < most) order.add(at++, word);
        }
        var before = new LinkedHashMap<>(seen);
        before.putAll(words);
        seen.clear();
        for (String word : order) seen.put(word, before.get(word));
    }

    private boolean shows(String word) {
        return shown.getOrDefault(word, true);
    }

    /** The board as the player wants it. */
    public Board apply(Board board) {
        if (shown.isEmpty()) return board;
        var kept = new ArrayList<Block>();
        for (Block block : blocks(board)) if (shows(block.word())) kept.add(block);
        if (ordered) kept = moved.isEmpty() ? sorted(kept) : placed(kept);
        var rows = new ArrayList<Board.Row>();
        kept.forEach(block -> rows.addAll(block.rows()));
        return new Board(board.title(), shows(PLACE) ? board.place() : null, shows(PLACE) ? board.icon() : null,
                shows(WHEN) ? board.when() : null, board.tint(), rows);
    }

    /** The server's order, with each moved line behind the nearest line before it in the player's order. */
    private ArrayList<Block> placed(List<Block> blocks) {
        var out = new ArrayList<Block>();
        for (Block block : blocks) if (!moved.contains(block.word())) out.add(block);
        String before = null;
        for (String word : shown.keySet()) {
            if (moved.contains(word)) {
                int at = 0;
                if (before != null) {
                    for (int i = 0; i < out.size(); i++) if (out.get(i).word().equals(before)) at = i + 1;
                }
                boolean here = false;
                for (Block block : blocks) {
                    if (!block.word().equals(word)) continue;
                    out.add(at++, block);
                    here = true;
                }
                if (here) before = word;
            } else if (out.stream().anyMatch(b -> b.word().equals(word))) before = word;
        }
        return out;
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
