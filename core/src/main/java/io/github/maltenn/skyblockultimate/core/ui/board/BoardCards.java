package io.github.maltenn.skyblockultimate.core.ui.board;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Cards that hang under our scoreboard, drawn as more lines of it: whichever {@link BoardLook} the player picked, the
 * column reads as one piece (Marc, 2026-12-29). Features describe the same rows as ever; this rearranges them and
 * draws what lies under them.
 *
 * @param look the scoreboard's look
 * @param tint the island's colour, {@code 0xFFRRGGBB}
 * @param icons whether lines may have pictures, as the scoreboard's own
 */
public record BoardCards(BoardLook look, int tint, boolean icons) {
    private static final float ICON = 9;
    private static final float ICON_GAP = 3;
    private static final float TILE_GAP = 2;
    private static final float SMALL = 8 / 9f;
    /** The longest value that fits a block of half the scoreboard's width. */
    private static final float HALF = 50;
    /** One block of {@link BoardLook#TILES}, known again by its style when its ground is drawn. */
    private static final BoxStyle TILE = BoxStyle.NONE.withPadding(new Insets(6, 3, 6, 3));
    private static final ColorRef WHITE = ColorRef.argb(0xFFFFFFFF);
    private static final ColorRef HYPIXEL_KEY = ColorRef.argb(0xFFFFFF55);

    /** Whether the lines are set in the game's font, whatever the player picked for the rest. */
    public boolean gameFont() {
        return look == BoardLook.HYPIXEL;
    }

    /**
     * {@code card}, already folded to the lines it may show, as lines of this scoreboard.
     *
     * @param icon the item that stands for the card, or null
     * @param width how wide a text is, for what fits beside each other
     */
    public Element.Box apply(Element.Box card, String icon, ToDoubleFunction<Element.Text> width) {
        List<Element> rows = new ArrayList<>();
        lines(card.child(), rows);
        if (icons && icon != null && look != BoardLook.HYPIXEL && look != BoardLook.TILES && !rows.isEmpty()) {
            rows.set(0, led(rows.getFirst(), icon));
        }
        List<Element> out = new ArrayList<>(rows.size());
        if (look == BoardLook.TILES) {
            tiles(rows, icons ? icon : null, width, out);
            return new Element.Box(new Element.Flow(false, out, TILE_GAP, Align.STRETCH), BoxStyle.NONE.withPadding(padding()));
        }
        for (Element row : rows) {
            out.add(ink(look == BoardLook.HYPIXEL ? sentence(row) : row));
        }
        float gap = switch (look) {
            case HYPIXEL -> 1;
            case LEDGER -> 5;
            default -> Ui.ROW_GAP;
        };
        return new Element.Box(new Element.Flow(false, out, gap, Align.STRETCH), BoxStyle.NONE.withPadding(padding()));
    }

    /** The scoreboard's own margins; the top one is what is left after the line between two cards. */
    private Insets padding() {
        return switch (look) {
            case HYPIXEL -> new Insets(3, 0, 3, 1);
            case LEDGER -> new Insets(8, 2, 6, 3);
            case TILES -> new Insets(0, 1, 0, 0);
            default -> new Insets(7, 3, 7, 4);
        };
    }

    /** Every line by itself, also those a card keeps together in a group. */
    private static void lines(Element element, List<Element> out) {
        if (element instanceof Element.Flow flow && !flow.horizontal()) {
            flow.children().forEach(child -> lines(child, out));
        } else {
            out.add(element);
        }
    }

    /** The card's picture before its first line, unless that has one. */
    private static Element led(Element row, String icon) {
        if (!(row instanceof Element.Flow flow) || !(flow.children().getFirst() instanceof Element.Text)) {
            return row;
        }
        List<Element> parts = new ArrayList<>(flow.children().size() + 2);
        parts.add(new Element.ItemIcon(icon, ICON));
        if (flow.gap() == 0) {
            parts.add(new Element.Spacer(ICON_GAP, 0));
        }
        parts.addAll(flow.children());
        return new Element.Flow(true, parts, flow.gap(), flow.cross());
    }

    /** A word and its value, with the picture before the word or null. */
    private record Fact(Element.Text label, Element.Text value, Element.ItemIcon picture) {
        static Fact of(Element row) {
            if (!(row instanceof Element.Flow flow) || !flow.horizontal()) {
                return null;
            }
            List<Element> parts = flow.children();
            int n = parts.size();
            if (n < 3 || !(parts.get(n - 1) instanceof Element.Text value) || !(parts.get(n - 2) instanceof Element.Flex)
                    || !(parts.get(n - 3) instanceof Element.Text label)) {
                return null;
            }
            Element.ItemIcon picture = null;
            for (int i = 0; i < n - 3; i++) {
                if (parts.get(i) instanceof Element.ItemIcon item && picture == null) {
                    picture = item;
                } else if (!(parts.get(i) instanceof Element.Spacer)) {
                    return null;
                }
            }
            return new Fact(label, value, picture);
        }
    }

    /** "Word: value", as Hypixel writes its own lines. */
    private static Element sentence(Element row) {
        Fact fact = Fact.of(row);
        if (fact == null) {
            return row;
        }
        List<Span> spans = new ArrayList<>(fact.label().spans());
        Span last = spans.getLast();
        spans.set(spans.size() - 1, new Span(last.text() + (last.text().endsWith(":") ? " " : ": "), last.color(), last.bold()));
        spans.addAll(fact.value().spans());
        return new Element.Text(spans, fact.value().color(), TextShadow.NONE, 1);
    }

    /** The texts in the scoreboard's colours; what has a state keeps it. */
    private Element ink(Element e) {
        return switch (e) {
            case Element.Text text -> text(text, 1);
            case Element.Flow flow -> new Element.Flow(flow.horizontal(), flow.children().stream().map(this::ink).toList(),
                    flow.gap(), flow.cross());
            case Element.Flex flex -> new Element.Flex(ink(flex.child()), flex.weight());
            case Element.Columns row -> new Element.Columns(ink(row.label()),
                    row.cells().stream().map(cell -> text(cell, 1)).toList(), row.names());
            default -> e;
        };
    }

    private Element.Text text(Element.Text text, float scale) {
        return new Element.Text(text.spans().stream().map(span -> new Span(span.text(), ink(span.color()), span.bold())).toList(),
                ink(text.color()), TextShadow.NONE, text.scale() * scale);
    }

    private ColorRef ink(ColorRef color) {
        if (ThemeTokens.TEXT.equals(color)) {
            return WHITE;
        }
        if (ThemeTokens.HUD_LABEL.equals(color)) {
            return look == BoardLook.HYPIXEL ? WHITE : ThemeTokens.TEXT_SECONDARY;
        }
        return look == BoardLook.HYPIXEL && ThemeTokens.KEY_VALUE.equals(color) ? HYPIXEL_KEY : color;
    }

    private void tiles(List<Element> rows, String icon, ToDoubleFunction<Element.Text> width, List<Element> out) {
        List<Fact> pair = new ArrayList<>(2);
        List<Element> strip = new ArrayList<>();
        String next = icon;
        for (Element row : rows) {
            Fact fact = Fact.of(row);
            if (fact == null) {
                across(pair, out);
                strip.add(ink(row));
                continue;
            }
            strip(strip, out);
            pair.add(fact.picture() != null || next == null ? fact
                    : new Fact(fact.label(), fact.value(), new Element.ItemIcon(next, ICON)));
            next = null; // the first block has the card's picture
            if (width.applyAsDouble(fact.value()) > HALF) {
                // Too long for half the width: it has a line of its own, and so has the one before it.
                Fact wide = pair.removeLast();
                across(pair, out);
                pair.add(wide);
                across(pair, out);
            } else if (pair.size() == 2) {
                across(pair, out);
            }
        }
        across(pair, out);
        strip(strip, out);
    }

    private void across(List<Fact> pair, List<Element> out) {
        if (pair.isEmpty()) {
            return;
        }
        List<Element> blocks = new ArrayList<>(2);
        for (Fact fact : pair) {
            Element word = text(fact.label(), SMALL);
            if (fact.picture() != null) {
                word = new Element.Flow(true, List.of(word, new Element.Flex(new Element.Spacer(4, 0), 1), fact.picture()), 0,
                        Align.CENTER);
            }
            blocks.add(new Element.Flex(new Element.Box(new Element.Flow(false, List.of(word, text(fact.value(), 1)), 1,
                    Align.STRETCH), TILE), 1));
        }
        out.add(blocks.size() == 1 ? ((Element.Flex) blocks.getFirst()).child()
                : new Element.Flow(true, blocks, TILE_GAP, Align.STRETCH));
        pair.clear();
    }

    /** The lines that are not a word and a value, together on one wide block. */
    private static void strip(List<Element> lines, List<Element> out) {
        if (!lines.isEmpty()) {
            out.add(new Element.Box(new Element.Flow(false, List.copyOf(lines), TILE_GAP, Align.STRETCH), TILE));
            lines.clear();
        }
    }

    // ---- What lies under the text -------------------------------------------------------------------

    /** What a card's own lines stand on: dots to the values, rules between the lines, or blocks. */
    public void ground(LayoutNode card, Theme theme, Painter out) {
        BoardLook.Ink ink = BoardLook.Ink.of(theme, tint);
        if (look == BoardLook.TILES) {
            blocks(card, 0, 0, theme, ink, out);
            return;
        }
        if (card.children().isEmpty()) {
            return;
        }
        LayoutNode rows = card.children().getFirst();
        float x = card.childX()[0];
        float y = card.childY()[0];
        for (int i = 0; i < rows.children().size(); i++) {
            LayoutNode row = rows.children().get(i);
            float top = y + rows.childY()[i];
            if (look == BoardLook.LEDGER && i > 0 && !(row.element() instanceof Element.Bar) && row.height() >= 7) {
                out.fillRect(2, top - 3, card.width() - 2, 1, 0, ink.line());
            } else if (look == BoardLook.RECEIPT || look == BoardLook.HEADER_RECEIPT) {
                leader(row, x + rows.childX()[i], top, out);
            }
        }
    }

    /** Dots over the space between a word and the value at the other end of its line. */
    private static void leader(LayoutNode row, float x, float y, Painter out) {
        if (Fact.of(row.element()) == null || row.children().size() < 3) {
            return;
        }
        int last = row.children().size() - 1;
        float from = x + row.childX()[last - 2] + row.children().get(last - 2).width() + 2;
        BoardLook.dots(out, from, y + row.childY()[last] + 7, x + row.childX()[last] - 2);
    }

    private static void blocks(LayoutNode node, float x, float y, Theme theme, BoardLook.Ink ink, Painter out) {
        if (node.element() instanceof Element.Box box && box.style() == TILE) {
            BoardLook.block(out, ink, opacity(theme), x, y, node.width(), node.height(), ink.tile());
            return;
        }
        for (int i = 0; i < node.children().size(); i++) {
            blocks(node.children().get(i), x + node.childX()[i], y + node.childY()[i], theme, ink, out);
        }
    }

    /**
     * The one ground of all cards in a column.
     *
     * @param seam the height over {@code y} up to the scoreboard this goes on from, or 0 when it stands alone
     * @param px one of the cards' pixels
     */
    public void surface(Painter out, Theme theme, float x, float y, float width, float height, float seam, float px) {
        BoardLook.Ink ink = BoardLook.Ink.of(theme, tint);
        float opacity = opacity(theme);
        float top = y - seam;
        float tall = height + seam;
        if (look == BoardLook.TILES) {
            return; // each block is its own
        }
        if (look == BoardLook.HYPIXEL) {
            out.fillRect(x, top, width, tall, 0, BoardLook.seen(0xFF000000, 0.45f, opacity));
            return;
        }
        if (ink.outline() != 0) {
            int line = BoardLook.seen(ink.outline(), 1, opacity);
            out.fillRect(x - px, top, px, tall + px, 0, line);
            out.fillRect(x + width, top, px, tall + px, 0, line);
            out.fillRect(x, y + height, width, px, 0, line);
            if (seam <= 0) {
                out.fillRect(x - px, y - px, width + 2 * px, px, 0, line);
            }
        }
        out.fillRect(x, top, width, tall, 0, BoardLook.seen(ink.back(), ink.game() ? 0.75f : 1, opacity));
        if (look == BoardLook.LEDGER) {
            out.fillRect(x, top, 2 * px, tall, 0, ink.tint());
        }
    }

    /** The line between two cards, or between the scoreboard and the first of them; {@code y} is its top. */
    public void divider(Painter out, Theme theme, float x, float y, float width, float px) {
        switch (look) {
            case RECEIPT, HEADER_RECEIPT -> BoardLook.dashes(out, x + 7 * px, y, x + width - 7 * px, px);
            case LEDGER -> out.fillRect(x + 2 * px, y, width - 2 * px, px, 0, BoardLook.Ink.of(theme, tint).line());
            case HEADER -> out.fillRect(x + 7 * px, y, width - 14 * px, px, 0, BoardLook.Ink.of(theme, tint).line());
            case HYPIXEL, TILES -> { }
        }
    }

    private static float opacity(Theme theme) {
        return (theme.color(ThemeTokens.HUD_BACKGROUND) >>> 24) / 255f;
    }
}
