package io.github.maltenn.skyblockultimate.core.ui.board;

import java.util.List;

/**
 * What a scoreboard says, taken apart so any {@link BoardLook} can draw it. Every number keeps the
 * server's word for it.
 *
 * @param title the scoreboard's own title, shown only where {@code place} is null or the look has a
 *     title line; may be null
 * @param place where the player is, or null
 * @param icon the item that stands for the place, or null for none
 * @param when the SkyBlock time and date, or null
 * @param tint the island's colour, {@code 0xFFRRGGBB}
 * @param rows the lines, in order
 */
public record Board(String title, String place, String icon, String when, int tint, List<Row> rows) {
    /** The coin as a {@link Value}'s icon: {@link io.github.maltenn.skyblockultimate.core.ui.PixelArt} draws it. */
    public static final String COIN = io.github.maltenn.skyblockultimate.api.ui.Ui.COIN;

    public Board {
        rows = List.copyOf(rows);
    }

    /** One line. */
    public sealed interface Row {
        /** The server left a blank line before this one. */
        boolean gap();
    }

    /**
     * A word and its value ("Purse", "1,240,500").
     *
     * @param icon its picture, or null
     * @param wordless only the picture stands for the word ("Symbols without words"); never without a picture
     */
    public record Value(String label, String value, int argb, String icon, boolean gap, boolean wordless) implements Row {
        public Value {
            wordless &= icon != null;
        }

        public Value(String label, String value, int argb, String icon, boolean gap) {
            this(label, value, argb, icon, gap, false);
        }

        /** The word as it is drawn: empty where the picture says it. */
        String word() {
            return wordless ? "" : label;
        }
    }

    /** A word over the lines after it ("Objective"), with the server's arrow, or null, at its right. */
    public record Heading(String word, String arrow, boolean gap) implements Row {
    }

    /** The server's own line in its own colours. {@code score} is a real score, or null. */
    public record Line(List<Run> runs, String score, boolean gap) implements Row {
        public Line {
            runs = List.copyOf(runs);
        }

        public String text() {
            StringBuilder out = new StringBuilder();
            runs.forEach(run -> out.append(run.text()));
            return out.toString();
        }
    }

    /** A piece of a line in one colour. */
    public record Run(String text, int argb) {
    }
}
