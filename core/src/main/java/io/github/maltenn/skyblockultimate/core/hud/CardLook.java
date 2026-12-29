package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import java.util.ArrayList;
import java.util.List;

/**
 * How the HUD draws a plain card (rounds 12 to 14, Marc's picks). Features describe the same rows in
 * every look; this rearranges them after the card is folded to the lines it may show.
 */
public enum CardLook {
    /** The rows alone, for a HUD without our Appearance module. */
    PLAIN,
    /** The card's icon, one word and its value. Every row while the card is open. */
    LINE,
    /** The card's progress as a ring around its icon, the rows beside it. */
    RING,
    /** The first row's value large with its word under it, then the other rows. */
    NUMBER,
    /** Each row a small block of its own, its word over its value. */
    TILES,
    /** Outlined text with nothing behind it (round 18), over the player's drop shadow. */
    BARE,
    /** The default (round 14): the rows on a card, with the icon on a block over its corner. */
    BADGE;

    private static final float LINE_ICON = 11;
    private static final float RING_SIZE = 24;
    private static final float RING_ICON = 12;
    private static final float BADGE_ICON = 12;
    /** How far the badge stands out of the card, to the left and up. */
    public static final float BADGE_OUT = 5;
    /** A docked badge: the icon at the panel's corner, the rows beside it. */
    private static final float DOCKED_GAP = 5;
    private static final Insets DOCKED_PAD = new Insets(3, 4, 6, 4);
    /** The icon is a little taller than a line of text: the first line is level with its middle. */
    private static final BoxStyle DOCKED_ROWS = BoxStyle.NONE.withPadding(new Insets(0, 1, 0, 0));
    private static final BoxStyle BADGE_ROOM = BoxStyle.NONE.withPadding(new Insets(BADGE_OUT, BADGE_OUT, 0, 0));
    private static final float BIG = 1.6f;
    /** Scaled text sits high on its line; this puts it back in the middle between the edge and its word. */
    private static final float BIG_DROP = 3;
    /** Two tiles side by side. */
    private static final int TILES_ACROSS = 2;
    /** With the line between two docked cards their tiles stand as far apart as the tiles of one card. */
    private static final BoxStyle DOCKED_TILES = BoxStyle.NONE.withPadding(new Insets(0, 0, 0, 1));
    private static final int NIGHT = 0xFF0B0C20;

    public static CardLook of(String name) {
        return switch (name) {
            case "ring" -> RING;
            case "number" -> NUMBER;
            case "tiles" -> TILES;
            case "bare" -> BARE;
            case "line" -> LINE;
            default -> BADGE;
        };
    }

    /** Whether cards of this look that touch may share one panel. */
    boolean joins() {
        return this != TILES && this != BARE && this != BADGE;
    }

    /** Whether a closed card shows a single line. */
    boolean single() {
        return this == LINE;
    }

    /**
     * {@code card}, already folded, in this look; anything that is not a plain card stays as it is.
     *
     * @param open whether the card shows all its rows now (the pointer is on it, or the details key)
     */
    Element.Box apply(Element.Box card, Id widget, boolean open) {
        return apply(card, widget, open, false);
    }

    /** Whether docked cards of this look stand on one panel ({@link Dock}); the others are one column without it. */
    boolean panel() {
        return this != TILES && this != BARE;
    }

    /** @param docked whether it is part of a docked panel: its badge stands inside then, with no block of its own */
    Element.Box apply(Element.Box card, Id widget, boolean open, boolean docked) {
        if (this == PLAIN || !BoxStyle.HUD_PANEL.equals(card.style()) || !(card.child() instanceof Element.Flow rows)
                || rows.horizontal() || rows.children().isEmpty()) {
            return card;
        }
        Pictured p = Pictured.of(lines(rows, open), CardIcons.of(widget));
        return switch (this) {
            case PLAIN -> card;
            case LINE -> line(p, open);
            case RING -> ring(p);
            case NUMBER -> number(p);
            case TILES -> docked ? new Element.Box(tiles(p), DOCKED_TILES) : tiles(p);
            case BARE -> bare(p);
            case BADGE -> docked && p.picture(BADGE_ICON) != null
                    ? beside(p.picture(BADGE_ICON), new Element.Box(p.rows(), DOCKED_ROWS), DOCKED_GAP, Align.START, DOCKED_PAD)
                    : badge(p);
        };
    }

    /**
     * The rows this design arranges. A row can be a block of lines (the dungeon card's run and what
     * happens now); the designs that place each line apart take them one by one.
     */
    private Element.Flow lines(Element.Flow rows, boolean open) {
        if (this == BADGE || this == BARE || rows.children().stream().noneMatch(CardLook::block)) {
            return rows;
        }
        List<Element> all = new ArrayList<>();
        for (Element row : rows.children()) {
            if (block(row)) {
                all.addAll(((Element.Flow) row).children());
            } else {
                all.add(row);
            }
        }
        return new Element.Flow(false, this == LINE && !open && !all.isEmpty() ? all.subList(0, 1) : all, rows.gap(), rows.cross());
    }

    private static boolean block(Element row) {
        return row instanceof Element.Flow flow && !flow.horizontal();
    }

    /**
     * A card's rows and the one picture that stands for it. Round 12 (Marc): never the same picture
     * twice. A card whose only picture leads its first row gives it away (the skill's own icon); one
     * with more of them keeps them and needs none ({@code item} is null).
     */
    private record Pictured(Element.Flow rows, String item, int tint) {
        static Pictured of(Element.Flow rows, CardIcons.Icon icon) {
            if (icon == null) {
                return new Pictured(rows, null, 0xFFA78BFF);
            }
            int tint = 0xFF000000 | icon.rgb();
            List<String> shown = new ArrayList<>();
            rows.children().forEach(row -> pictures(row, shown));
            String first = lead(rows.children().getFirst());
            if (shown.size() == 1 && first != null) {
                return new Pictured(withoutLead(rows), first, tint);
            }
            return new Pictured(rows, first != null || shown.contains(icon.item()) ? null : icon.item(), tint);
        }

        Element picture(float size) {
            return item == null ? null : new Element.ItemIcon(item, size);
        }
    }

    private static Element.Box line(Pictured p, boolean open) {
        Element.Flow rows = p.rows();
        if (!open) {
            // One slim line: its meter waits with the other rows.
            rows = new Element.Flow(false, rows.children().stream().filter(row -> bar(row) == null).toList(), rows.gap(),
                    rows.cross());
        }
        if (rows.children().isEmpty()) {
            rows = p.rows();
        }
        return beside(p.picture(LINE_ICON), rows, 4, open ? Align.START : Align.CENTER, new Insets(3, 1, 5, 1));
    }

    private static Element.Box ring(Pictured p) {
        if (p.item() == null) {
            return new Element.Box(p.rows(), BoxStyle.HUD_PANEL);
        }
        float progress = 0;
        List<Element> kept = new ArrayList<>();
        for (Element row : p.rows().children()) {
            Element.Bar bar = bar(row);
            if (bar == null) {
                kept.add(row);
            } else {
                progress = bar.progress();
            }
        }
        var ring = new Element.Stack(List.of(new Element.Ring(progress, RING_SIZE, ColorRef.argb(p.tint()),
                ColorRef.argb(Colors.mix(NIGHT, p.tint(), 0.3f))), p.picture(RING_ICON)), Anchor.CENTER);
        return beside(ring, new Element.Flow(false, kept, p.rows().gap(), p.rows().cross()), 5, Align.CENTER,
                new Insets(2, 2, 5, 2));
    }

    private static Element.Box number(Pictured p) {
        Element.Flow rows = p.rows();
        Fact fact = Fact.of(rows.children().getFirst());
        if (fact == null) {
            return new Element.Box(rows, BoxStyle.HUD_PANEL);
        }
        Element word = caption(fact.label());
        Element picture = fact.picture() != null ? fact.picture() : p.picture(Ui.SYMBOL_SIZE);
        var out = new ArrayList<Element>(rows.children().size() + 1);
        // Stretched to the card, a bare text would not move; the row keeps it at the left.
        out.add(new Element.Flow(false, List.of(
                new Element.Box(fact.value().withScale(BIG), BoxStyle.NONE.withPadding(new Insets(0, BIG_DROP, 0, 0))),
                picture == null ? word : new Element.Flow(true, List.of(picture, word), 3, Align.CENTER)),
                -1, Align.START));
        out.addAll(rows.children().subList(1, rows.children().size()));
        return new Element.Box(new Element.Flow(false, out, rows.gap(), rows.cross()), BoxStyle.HUD_PANEL);
    }

    private static Element.Box tiles(Pictured p) {
        List<Element> lines = new ArrayList<>();
        List<Element> across = new ArrayList<>();
        Element picture = p.picture(Ui.SYMBOL_SIZE);
        for (Element row : p.rows().children()) {
            Fact fact = Fact.of(row);
            if (fact == null) {
                flush(lines, across);
                lines.add(tile(row));
                continue;
            }
            Element word = caption(fact.label());
            Element own = fact.picture() != null ? fact.picture() : picture;
            picture = null; // the first tile carries the card's icon
            if (own != null) {
                word = new Element.Flow(true, List.of(own, word), 3, Align.CENTER);
            }
            across.add(new Element.Flex(tile(new Element.Flow(false, List.of(word, fact.value()), 1, Align.START)), 1));
            if (across.size() == TILES_ACROSS) {
                flush(lines, across);
            }
        }
        flush(lines, across);
        return new Element.Box(new Element.Flow(false, lines, 2, Align.STRETCH), BoxStyle.NONE);
    }

    private static void flush(List<Element> lines, List<Element> across) {
        if (!across.isEmpty()) {
            lines.add(new Element.Flow(true, across, 2, Align.STRETCH));
            across.clear();
        }
    }

    private static Element.Box tile(Element content) {
        return new Element.Box(content, BoxStyle.HUD_PANEL.withPadding(new Insets(4, 2, 4, 2)).withMinSize(0, 0));
    }

    private static Element.Box bare(Pictured p) {
        Element.Flow rows = (Element.Flow) outlined(p.rows());
        BoxStyle back = new BoxStyle(null, null, 0, 0, new Insets(4, 3, 4, 3), BoxStyle.HUD_MIN_WIDTH, 0, 0);
        Element picture = p.picture(LINE_ICON);
        return new Element.Box(picture == null ? rows
                : new Element.Flow(true, List.of(picture, new Element.Flex(rows, 1)), 4, Align.CENTER), back);
    }

    /** Whether this card, as {@link #apply} returned it, has one panel whose top edge can be dressed ({@link SeasonEdge}). */
    static boolean edged(Element card) {
        return hangs(card) || card instanceof Element.Box box && ThemeTokens.HUD_BACKGROUND.equals(box.style().background());
    }

    /** Whether this card, as {@link #apply} returned it, has a badge that stands out of its panel. */
    static boolean hangs(Element card) {
        return card instanceof Element.Box box && box.child() instanceof Element.Stack(List<Element> parts, Anchor at)
                && at == Anchor.TOP_LEFT && parts.getFirst() instanceof Element.Box panel && panel.style() == BADGE_ROOM;
    }

    private static Element.Box badge(Pictured p) {
        Element.Box card = new Element.Box(p.rows(), BoxStyle.HUD_PANEL);
        Element picture = p.picture(BADGE_ICON);
        if (picture == null) {
            return card;
        }
        card = new Element.Box(p.rows(), BoxStyle.HUD_PANEL.withPadding(new Insets(14, 3, 5, 3)));
        Element block = new Element.Box(picture, new BoxStyle(ColorRef.argb(Colors.mix(NIGHT, p.tint(), 0.38f)),
                ColorRef.argb(0xFF05061A), 1, 0, Insets.all(1), 0, 0, 0));
        return new Element.Box(new Element.Stack(List.of(new Element.Box(card, BADGE_ROOM), block),
                Anchor.TOP_LEFT), BoxStyle.NONE);
    }

    private static Element.Box beside(Element picture, Element rows, float gap, Align cross, Insets padding) {
        if (picture == null) {
            return new Element.Box(rows, BoxStyle.HUD_PANEL);
        }
        return new Element.Box(new Element.Flow(true, List.of(picture, new Element.Flex(rows, 1)), gap, cross),
                BoxStyle.HUD_PANEL.withPadding(padding));
    }

    /** A row of a word and a value with its own picture or null; null for any other row. */
    private record Fact(Element.Text label, Element.Text value, Element picture) {
        static Fact of(Element row) {
            if (!(row instanceof Element.Flow flow) || !flow.horizontal() || flow.children().size() < 2
                    || !(flow.children().getLast() instanceof Element.Text value)) {
                return null;
            }
            Element.Text label = null;
            for (Element part : flow.children().subList(0, flow.children().size() - 1)) {
                if (part instanceof Element.Text text) {
                    label = text;
                }
            }
            return label == null ? null : new Fact(label, value,
                    lead(row) == null ? null : flow.children().getFirst());
        }
    }

    /** The meter a row is, bare or in its spacing box, or null. */
    private static Element.Bar bar(Element row) {
        return row instanceof Element.Bar bar ? bar
                : row instanceof Element.Box box && box.style().background() == null ? bar(box.child()) : null;
    }

    /** The item a row starts with, or null. */
    private static String lead(Element row) {
        return row instanceof Element.Flow flow && flow.horizontal() && !flow.children().isEmpty()
                && flow.children().getFirst() instanceof Element.ItemIcon icon ? icon.itemId() : null;
    }

    private static void pictures(Element e, List<String> out) {
        switch (e) {
            case Element.ItemIcon icon -> out.add(icon.itemId());
            case Element.Flow flow -> flow.children().forEach(child -> pictures(child, out));
            case Element.Stack stack -> stack.children().forEach(child -> pictures(child, out));
            case Element.Box box -> pictures(box.child(), out);
            case Element.Flex flex -> pictures(flex.child(), out);
            case Element.Columns row -> pictures(row.label(), out);
            default -> { }
        }
    }

    /** {@code e} with every text outlined and every filled box inside it left out. */
    private static Element outlined(Element e) {
        return switch (e) {
            case Element.Text text -> text.withShadow(TextShadow.OUTLINE);
            case Element.Flow flow -> new Element.Flow(flow.horizontal(),
                    flow.children().stream().map(CardLook::outlined).toList(), flow.gap(), flow.cross());
            case Element.Flex flex -> new Element.Flex(outlined(flex.child()), flex.weight());
            case Element.Columns row -> new Element.Columns(outlined(row.label()),
                    row.cells().stream().map(cell -> cell.withShadow(TextShadow.OUTLINE)).toList(), row.names());
            case Element.Box box -> new Element.Box(outlined(box.child()), box.style().withBackground(null)
                    .withBorder(null, 0));
            default -> e;
        };
    }

    private static Element.Flow withoutLead(Element.Flow rows) {
        var first = (Element.Flow) rows.children().getFirst();
        int from = first.children().size() > 1 && first.children().get(1) instanceof Element.Spacer ? 2 : 1;
        var out = new ArrayList<>(rows.children());
        out.set(0, new Element.Flow(true, first.children().subList(from, first.children().size()), first.gap(),
                first.cross()));
        return new Element.Flow(false, out, rows.gap(), rows.cross());
    }

    private static Element caption(Element.Text label) {
        StringBuilder words = new StringBuilder();
        label.spans().forEach(span -> words.append(span.text()));
        return Ui.flat(Span.of(words.toString(), ThemeTokens.HUD_LABEL));
    }
}
