package io.github.maltenn.skyblockultimate.core.ui.board;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.PixelArt;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The scoreboard designs Marc kept (rounds 12 and 13; the mocks are {@code sb12} in
 * docs/design/overhaul/mocks/r12.js). Each draws the same {@link Board}.
 */
public enum BoardLook {
    /** The default: the place large, then word, dots, number, like a shop receipt. */
    RECEIPT,
    /** Hypixel's own order in the game font, without the empty lines, the server line and the web address. */
    HYPIXEL,
    /** A dark block with an edge in the island's colour and a hairline under every row. */
    LEDGER,
    /** The place with its icon on a header in the island's colour. */
    HEADER,
    /** Every number in a small block of its own. */
    TILES,
    /** {@link #HEADER} over {@link #RECEIPT}'s rows. */
    HEADER_RECEIPT;

    private final String id = name().toLowerCase(Locale.ROOT);

    /** How far each value has risen into its place, 0 to 1 (1 for one that did not just change). */
    @FunctionalInterface
    public interface Rise {
        Rise STILL = (label, value) -> 1;

        float of(String label, String value);
    }

    /**
     * How a board is drawn.
     *
     * @param theme the colours; the vanilla theme draws in the game's greys
     * @param crisp the game font: text sits on whole pixels at its own size
     * @param edge the edge every text gets
     * @param opacity the background's opacity, 0 to 1
     * @param goesOn whether cards hang right under it ({@link BoardCards}), so that it has no lower edge
     */
    public record Pen(TextMeasurer measure, Theme theme, boolean crisp, TextShadow edge, float opacity, Rise rise,
            boolean goesOn) {
        public Pen(TextMeasurer measure, Theme theme, boolean crisp, TextShadow edge, float opacity, Rise rise) {
            this(measure, theme, crisp, edge, opacity, rise, false);
        }
    }

    /** The widest and highest a recorded board is. */
    public record Drawn(DrawList list, float width, float height) {
    }

    private static final float MIN_WIDTH = 104;
    private static final float ROW = 12;
    private static final float ICON = 9;
    private static final float ICON_GAP = 3;
    private static final float LEADER = 10;
    private static final float GAP = 3;
    private static final float TILE_GAP = 2;

    public static BoardLook of(String name) {
        for (BoardLook look : values()) {
            if (look.id().equals(name)) {
                return look;
            }
        }
        return RECEIPT;
    }

    /** The name the setting stores. */
    public String id() {
        return id;
    }

    /** The width this board needs, before any easing. */
    public float width(Board board, Pen pen) {
        return new Draw(this, board, pen).natural();
    }

    /** Records the board {@code width} wide with its top-left corner at the origin. */
    public Drawn draw(Board board, Pen pen, float width) {
        return new Draw(this, board, pen).at(width);
    }

    /** The colours of one board. */
    record Ink(boolean game, int back, int outline, int text, int quiet, int line, int tint, int tileLight,
            int tileDark, int night, int tile, int well) {
        /** @param island the island's own colour; a color set that turns the panels puts its accent in the place of it */
        static Ink of(Theme theme, int island) {
            boolean game = !Surfaces.blocky(theme);
            int tint = Themes.wornBy(theme).set() == null ? island : theme.color(ThemeTokens.ACCENT);
            int panel = theme.color(ThemeTokens.HUD_BACKGROUND) | 0xFF000000; // the same as every card's (round 18)
            return game ? new Ink(true, 0xFF000000, 0, 0xFFFFFFFF, 0xFFD0D0D0, 0x30FFFFFF, tint, 0x28FFFFFF, 0x40000000,
                            0xFF101010, 0xFF1A1A1A, 0xFF0B0C20)
                    : new Ink(false, panel, Themes.night(theme, 0xFF05061A), 0xFFFFFFFF,
                            theme.color(ThemeTokens.TEXT_SECONDARY), 0x17FFFFFF, tint, Themes.night(theme, 0xFF484F8C),
                            Themes.night(theme, 0xFF0D0F28), Themes.night(theme, 0xFF14162C),
                            Themes.night(theme, 0xFF1D2046), Themes.night(theme, 0xFF0B0C20));
        }

        /** The island's colour laid over the board's own at {@code share}. */
        int tinted(float share) {
            return Colors.mix(night, tint, share);
        }
    }

    // What the cards under a board share with it (BoardCards).

    /** {@code argb} at the board's opacity times {@code share}. */
    static int seen(int argb, float share, float opacity) {
        return Colors.withAlpha(argb, Math.round((argb >>> 24) * Math.clamp(opacity * share, 0f, 1f)));
    }

    static void dots(Painter out, float from, float y, float to) {
        for (float x = (float) Math.ceil(from / 3) * 3; x + 1 <= to; x += 3) {
            out.fillRect(x, y, 1, 1, 0, 0x55FFFFFF);
        }
    }

    static void dashes(Painter out, float from, float y, float to, float px) {
        for (float x = from; x < to; x += 5 * px) {
            out.fillRect(x, y, Math.min(3 * px, to - x), px, 0, 0x44FFFFFF);
        }
    }

    static void block(Painter out, Ink ink, float opacity, float x, float y, float w, float h, int fill) {
        if (ink.outline() != 0) {
            out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, seen(ink.outline(), 1, opacity));
        }
        out.fillRect(x, y, w, h, 0, seen(fill, ink.game() ? 0.75f : 1, opacity));
        Surfaces.bevel(out, x, y, w, h, false, seen(ink.tileLight(), 1, opacity), seen(ink.tileDark(), 1, opacity));
    }

    /** One board being measured or recorded. */
    private static final class Draw {
        private final BoardLook look;
        private final Board board;
        private final Pen pen;
        private final Ink ink;
        private final TextStyle body = TextStyle.BODY;
        private final TextStyle strong = TextStyle.MEDIUM;
        private final TextStyle small;
        private final TextStyle big;
        private DrawList out = new DrawList();
        private float width;

        Draw(BoardLook look, Board board, Pen pen) {
            this.look = look;
            this.board = board;
            this.pen = pen;
            this.ink = Ink.of(pen.theme(), board.tint());
            // The game font is only itself at its own size.
            this.small = pen.crisp() || look == HYPIXEL ? TextStyle.BODY : TextStyle.CAPTION;
            this.big = pen.crisp() ? TextStyle.MEDIUM : TextStyle.MEDIUM.withSize(11);
        }

        private float padX() {
            return switch (look) {
                case HYPIXEL -> 3;
                case LEDGER -> 6;
                case TILES -> 0;
                default -> 7;
            };
        }

        // ---- measuring ------------------------------------------------------------------------

        float natural() {
            float w = look == HYPIXEL ? 0 : MIN_WIDTH;
            float pad = 2 * padX();
            float place = place() == null ? 0 : wide(place(), look == RECEIPT ? big : strong);
            float when = board.when() == null ? 0 : wide(board.when(), small);
            w = Math.max(w, switch (look) {
                case LEDGER -> pad + place + (board.icon() == null ? 0 : ICON + ICON_GAP) + (when == 0 ? 0 : 8 + when);
                case HEADER, HEADER_RECEIPT -> 12 + (board.icon() == null ? 0 : 25) + Math.max(place, when);
                case TILES -> 12 + Math.max(place, when);
                default -> pad + Math.max(place, when);
            });
            if (look == HYPIXEL && board.title() != null) {
                w = Math.max(w, pad + wide(board.title(), strong));
            }
            float tiles = 0;
            for (Board.Row row : board.rows()) {
                w = Math.max(w, switch (row) {
                    case Board.Value v when look == TILES -> {
                        tiles = Math.max(tiles, tile(v));
                        yield 0;
                    }
                    case Board.Value v when look == HYPIXEL -> pad + lead(v) + wide(v.value(), strong);
                    case Board.Value v -> pad + (v.icon() == null ? 0 : ICON + ICON_GAP) + wide(v.word(), body) + LEADER
                            + wide(v.value(), strong);
                    case Board.Heading h -> tasks() + wide(h.word(), body)
                            + (h.arrow() == null ? 0 : 4 + wide(h.arrow(), body));
                    case Board.Line l -> tasks() + wide(l) + (l.score() == null ? 0 : 8 + wide(l.score(), strong));
                });
            }
            return (float) Math.ceil(Math.max(w, tiles * 2 + TILE_GAP));
        }

        /** The padding on both sides of a line that is not a value. */
        private float tasks() {
            return look == TILES ? 12 : 2 * padX();
        }

        private float tile(Board.Value v) {
            if (v.wordless()) {
                return 12 + ICON + 4 + wide(v.value(), strong);
            }
            return 12 + Math.max(wide(v.label(), small) + (v.icon() == null ? 0 : ICON + 4), wide(v.value(), strong));
        }

        /** What stands before a value on Hypixel's own board: the word, or its picture alone. */
        private float lead(Board.Value v) {
            return v.wordless() ? ICON + ICON_GAP : wide(v.label() + ": ", body);
        }

        private float wide(String text, TextStyle style) {
            return pen.measure().width(text, style);
        }

        private float wide(Board.Line line) {
            float w = 0;
            for (Board.Run run : line.runs()) {
                w += wide(run.text(), body);
            }
            return w;
        }

        private String place() {
            return board.place() != null ? board.place() : look == HYPIXEL ? null : board.title();
        }

        // ---- drawing --------------------------------------------------------------------------

        Drawn at(float w) {
            width = w;
            float height = switch (look) {
                case RECEIPT -> receipt();
                case HYPIXEL -> hypixel();
                case LEDGER -> ledger();
                case HEADER, HEADER_RECEIPT -> header();
                case TILES -> tiles();
            };
            DrawList content = out;
            out = new DrawList();
            surface(height);
            out.append(content);
            return new Drawn(out, width, height);
        }

        private void surface(float h) {
            switch (look) {
                case TILES -> { } // each tile is its own block
                case HYPIXEL -> out.fillRect(0, 0, width, h, 0, seen(0xFF000000, 0.45f));
                default -> {
                    if (ink.outline() != 0) {
                        int line = seen(ink.outline(), 1);
                        if (pen.goesOn()) {
                            out.fillRect(-1, -1, width + 2, 1, 0, line);
                            out.fillRect(-1, 0, 1, h, 0, line);
                            out.fillRect(width, 0, 1, h, 0, line);
                        } else {
                            out.strokeRect(-1, -1, width + 2, h + 2, 1, 0, line);
                        }
                    }
                    out.fillRect(0, 0, width, h, 0, seen(ink.back(), ink.game() ? 0.75f : 1));
                    if (look == LEDGER) {
                        out.fillRect(0, 0, 2, h, 0, ink.tint());
                    }
                }
            }
        }

        /** {@code argb} at the board's opacity times {@code share}. */
        private int seen(int argb, float share) {
            return BoardLook.seen(argb, share, pen.opacity());
        }

        private float receipt() {
            float y = 5;
            float x = padX();
            if (place() != null) {
                text(place(), x, y, big, Colors.mix(ink.text(), ink.tint(), 0.45f));
                y += pen.crisp() ? 11 : 13;
            }
            if (board.when() != null) {
                text(board.when(), x, y, small, ink.quiet());
                y += 10;
            }
            if (y > 5 && !board.rows().isEmpty()) {
                y += 1;
                dashes(x, y, width - x);
                y += 4;
            }
            return rows(y, x, width - x, true) + 3;
        }

        private float hypixel() {
            float y = 2;
            float x = padX();
            if (board.title() != null) {
                text(board.title(), Math.round((width - wide(board.title(), strong)) / 2), y, strong, 0xFFFFFF55);
                y += 10;
            }
            if (board.place() != null) {
                text(board.place(), x, y, body, 0xFFFFFFFF);
                y += 10;
            }
            if (board.when() != null) {
                text(board.when(), x, y, body, 0xFFD0D0D0);
                y += 10;
            }
            for (Board.Row row : board.rows()) {
                switch (row) {
                    case Board.Value v -> {
                        if (v.wordless()) {
                            icon(v.icon(), x, y);
                        } else {
                            text(v.label() + ": ", x, y, body, 0xFFFFFFFF);
                        }
                        value(v, x + lead(v), y);
                    }
                    case Board.Heading h -> heading(h, x, width - x, y, 0xFFFFFFFF);
                    case Board.Line l -> line(l, x, width - x, y);
                }
                y += 10;
            }
            return y;
        }

        private float ledger() {
            float y = 0;
            float x = padX() + 2;
            float right = width - padX();
            if (place() != null || board.when() != null) {
                out.fillRect(2, 0, width - 2, 14, 0, seen(ink.tinted(0.2f), 1));
                float px = x;
                if (board.icon() != null) {
                    out.item(board.icon(), px, 2.5f, ICON);
                    px += ICON + ICON_GAP;
                }
                if (place() != null) {
                    text(place(), px, 3, strong, ink.text());
                }
                if (board.when() != null) {
                    text(board.when(), right - wide(board.when(), small), pen.crisp() ? 3 : 3.5f, small, ink.quiet());
                }
                y = 14;
            }
            for (Board.Row row : board.rows()) {
                boolean value = row instanceof Board.Value;
                if (value || row.gap() || row instanceof Board.Heading) {
                    out.fillRect(2, y, width - 2, 1, 0, ink.line());
                    y += 1;
                }
                one(row, x, right, y + 1.5f, false);
                y += value ? 13 : ROW;
            }
            return y + 2;
        }

        private float header() {
            float y = 0;
            if (place() != null) {
                boolean two = board.when() != null;
                float h = two || board.icon() != null ? 28 : 17;
                out.fillHorizontalGradient(0, 0, width, h, 0, seen(ink.tinted(0.55f), 1), seen(ink.tinted(0.33f), 1), 0.5f,
                        seen(ink.tinted(0.12f), 1));
                out.fillRect(0, h, width, 1, 0, seen(ink.tinted(0.6f), 1));
                float x = 6;
                if (board.icon() != null) {
                    x = 5;
                    out.fillRect(x, 4, 20, 20, 0, Colors.mix(ink.well(), ink.tint(), 0.26f));
                    out.strokeRect(x, 4, 20, 20, 1, 0, Colors.mix(ink.well(), ink.tint(), 0.6f));
                    out.item(board.icon(), x + 3, 7, 14);
                    x += 25;
                }
                text(place(), x, two ? 5 : (h - 9) / 2, strong, ink.text());
                if (two) {
                    text(board.when(), x, 15, small, Colors.mix(ink.quiet(), 0xFFFFFFFF, 0.3f));
                }
                y = h + 1;
            }
            return rows(y + 4, padX(), width - padX(), look == HEADER_RECEIPT) + 3;
        }

        private float tiles() {
            float y = 0;
            if (place() != null) {
                float h = board.when() == null ? 15 : 25;
                block(0, y, width, h, ink.tinted(0.34f));
                text(place(), 6, y + 3, strong, ink.text());
                if (board.when() != null) {
                    text(board.when(), 6, y + 13, small, ink.quiet());
                }
                y += h + TILE_GAP;
            }
            List<Board.Value> pair = new ArrayList<>(2);
            List<Board.Row> lines = new ArrayList<>();
            for (int i = 0; i <= board.rows().size(); i++) {
                Board.Row row = i == board.rows().size() ? null : board.rows().get(i);
                if (row instanceof Board.Value v) {
                    y = strip(lines, y);
                    pair.add(v);
                    if (pair.size() == 2) {
                        y = across(pair, y);
                    }
                    continue;
                }
                y = across(pair, y);
                if (row != null) {
                    lines.add(row);
                }
            }
            return strip(lines, y) - TILE_GAP;
        }

        private float across(List<Board.Value> pair, float y) {
            if (pair.isEmpty()) {
                return y;
            }
            float w = pair.size() == 1 ? width : (float) Math.floor((width - TILE_GAP) / 2);
            // Without words a tile is one line.
            float h = pair.stream().allMatch(Board.Value::wordless) ? 15 : 25;
            for (int i = 0; i < pair.size(); i++) {
                Board.Value v = pair.get(i);
                float x = i == 0 ? 0 : width - w;
                block(x, y, w, h, tileFill());
                if (v.wordless()) {
                    float middle = y + (h - 9) / 2;
                    icon(v.icon(), x + 5, middle);
                    value(v, x + w - 6 - wide(v.value(), strong), middle);
                    continue;
                }
                text(v.label(), x + 6, y + 3, small, ink.quiet());
                value(v, x + 6, y + 13);
                if (v.icon() != null) {
                    icon(v.icon(), x + w - ICON - 4, y + 3);
                }
            }
            pair.clear();
            return y + h + TILE_GAP;
        }

        /** The lines that are not a word and a number, together on one wide block. */
        private float strip(List<Board.Row> lines, float y) {
            if (lines.isEmpty()) {
                return y;
            }
            float h = 4 + lines.size() * 11;
            block(0, y, width, h, tileFill());
            float ly = y + 3;
            for (Board.Row row : lines) {
                one(row, 6, width - 6, ly, false);
                ly += 11;
            }
            lines.clear();
            return y + h + TILE_GAP;
        }

        private int tileFill() {
            return ink.tile();
        }

        private void block(float x, float y, float w, float h, int fill) {
            BoardLook.block(out, ink, pen.opacity(), x, y, w, h, fill);
        }

        /** The rows of a receipt or a plain list, with a little air or a dashed line where a new part starts. */
        private float rows(float y, float x, float right, boolean dotted) {
            boolean values = false;
            for (int i = 0; i < board.rows().size(); i++) {
                Board.Row row = board.rows().get(i);
                boolean value = row instanceof Board.Value;
                if (values && !value) {
                    if (dotted) {
                        dashes(x, y + 1, right);
                        y += 5;
                    } else {
                        y += GAP;
                    }
                } else if (i > 0 && !value && (row.gap() || row instanceof Board.Heading)) {
                    // Numbers under numbers keep one step, wherever the server left a line empty.
                    y += GAP;
                }
                values = value;
                one(row, x, right, y, dotted);
                boolean next = i + 1 < board.rows().size() && board.rows().get(i + 1) instanceof Board.Value;
                y += value || next ? ROW : 11;
            }
            return y;
        }

        private void one(Board.Row row, float x, float right, float y, boolean dotted) {
            switch (row) {
                case Board.Value v -> {
                    float lx = x;
                    if (v.icon() != null) {
                        icon(v.icon(), lx, y);
                        lx += ICON + ICON_GAP;
                    }
                    if (!v.wordless()) {
                        text(v.label(), lx, y, body, ink.quiet());
                    }
                    float vx = right - wide(v.value(), strong);
                    if (dotted) {
                        dots(lx + wide(v.word(), body) + (v.wordless() ? 0 : 2), y + 7, vx - 2);
                    }
                    value(v, vx, y);
                }
                case Board.Heading h -> heading(h, x, right, y, ink.quiet());
                case Board.Line l -> line(l, x, right, y);
            }
        }

        private void heading(Board.Heading h, float x, float right, float y, int argb) {
            text(h.word(), x, y, body, argb);
            if (h.arrow() != null) {
                text(h.arrow(), right - wide(h.arrow(), body), y, body, argb);
            }
        }

        private void line(Board.Line l, float x, float right, float y) {
            float at = x;
            for (Board.Run run : l.runs()) {
                text(run.text(), at, y, body, run.argb());
                at += wide(run.text(), body);
            }
            if (l.score() != null) {
                text(l.score(), right - wide(l.score(), strong), y, strong, ink.quiet());
            }
        }

        /** A value that just changed rises into its place. */
        private void value(Board.Value v, float x, float y) {
            float risen = pen.rise().of(v.label(), v.value());
            text(v.value(), x, y + (pen.crisp() ? Math.round((1 - risen) * 7) : (1 - risen) * 7), strong,
                    Colors.scaleAlpha(v.argb(), Math.max(0.1f, risen)));
        }

        private void icon(String icon, float x, float y) {
            if (!PixelArt.symbol(out, icon, x, y)) {
                out.item(icon, x, y, ICON);
            }
        }

        private void text(String text, float x, float y, TextStyle style, int argb) {
            out.text(text, x, pen.crisp() ? Math.round(y) : y, style, argb, pen.edge());
        }

        /** Dots from a word to its number, on a fixed grid so rows line up. */
        private void dots(float from, float y, float to) {
            BoardLook.dots(out, from, y, to);
        }

        private void dashes(float from, float y, float to) {
            BoardLook.dashes(out, from, y, to, 1);
        }
    }
}
