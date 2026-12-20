package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import java.util.ArrayList;
import java.util.List;

/**
 * How the HUD draws a plain card (round 10, Marc and Lucas's picks). Features describe the same rows
 * in every look; this rearranges them after the card is folded to the lines it may show.
 */
public enum CardLook {
    /** The rows alone, as before round 10. */
    PLAIN,
    /** The default: the card's own icon on a tinted block at the left, the rows beside it. */
    ICON,
    /** The first row's value large with its word under it, then the other rows. */
    NUMBER;

    private static final float TILE_PAD = 2;
    private static final float ICON_SIZE = 16;
    /** A card with a single line gets a smaller block, so it stays a slim card. */
    private static final float SMALL_ICON = 10;
    private static final float BIG = 1.6f;
    /** Scaled text sits high on its line; this puts it back in the middle between the edge and its word. */
    private static final float BIG_DROP = 3;

    public static CardLook of(String name) {
        return switch (name) {
            case "plain" -> PLAIN;
            case "number" -> NUMBER;
            default -> ICON;
        };
    }

    /** {@code card}, already folded, in this look; anything that is not a plain card stays as it is. */
    Element.Box apply(Element.Box card, Id widget) {
        if (this == PLAIN || !BoxStyle.HUD_PANEL.equals(card.style()) || !(card.child() instanceof Element.Flow rows)
                || rows.horizontal() || rows.children().isEmpty()) {
            return card;
        }
        return this == ICON ? icon(rows, widget) : number(card, rows);
    }

    private static Element.Box icon(Element.Flow rows, Id widget) {
        CardIcons.Icon icon = CardIcons.of(widget);
        if (icon == null) {
            return new Element.Box(rows, BoxStyle.HUD_PANEL);
        }
        // Round 12 (Marc): never the same picture twice. A card whose only picture leads its first row
        // gives it to the block (the skill's own icon); one with more of them needs no block.
        List<String> shown = new ArrayList<>();
        rows.children().forEach(row -> pictures(row, shown));
        String first = lead(rows.children().getFirst());
        String item = icon.item();
        if (shown.size() == 1 && first != null) {
            item = first;
            rows = withoutLead(rows);
        } else if (first != null || shown.contains(item)) {
            return new Element.Box(rows, BoxStyle.HUD_PANEL);
        }
        float size = rows.children().size() > 1 ? ICON_SIZE : SMALL_ICON;
        int tint = 0xFF000000 | icon.rgb();
        var tile = new Element.Box(new Element.ItemIcon(item, size),
                new BoxStyle(ColorRef.argb(Colors.mix(0xFF0B0C20, tint, 0.24f)),
                        ColorRef.argb(Colors.mix(0xFF0B0C20, tint, 0.5f)), 1, 0, Insets.all(TILE_PAD - 1), 0, 0, 0));
        return new Element.Box(new Element.Flow(true, List.of(tile, new Element.Flex(rows, 1)), 5, Align.CENTER),
                BoxStyle.HUD_PANEL.withPadding(new Insets(2, 2, 5, 2)));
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
            default -> { }
        }
    }

    private static Element.Flow withoutLead(Element.Flow rows) {
        var first = (Element.Flow) rows.children().getFirst();
        int from = first.children().size() > 1 && first.children().get(1) instanceof Element.Spacer ? 2 : 1;
        var out = new ArrayList<>(rows.children());
        out.set(0, new Element.Flow(true, first.children().subList(from, first.children().size()), first.gap(),
                first.cross()));
        return new Element.Flow(false, out, rows.gap(), rows.cross());
    }

    private static Element.Box number(Element.Box card, Element.Flow rows) {
        if (!(rows.children().getFirst() instanceof Element.Flow first) || !first.horizontal()
                || first.children().size() < 2 || !(first.children().getLast() instanceof Element.Text value)) {
            return card;
        }
        Element.Text label = null;
        for (Element part : first.children().subList(0, first.children().size() - 1)) {
            if (part instanceof Element.Text text) {
                label = text;
            }
        }
        if (label == null) {
            return card;
        }
        var out = new ArrayList<Element>(rows.children().size() + 1);
        // Stretched to the card, a bare text would not move; the row keeps it at the left.
        out.add(new Element.Flow(false, List.of(
                new Element.Box(value.withScale(BIG), BoxStyle.NONE.withPadding(new Insets(0, BIG_DROP, 0, 0))),
                caption(label)), -BIG_DROP, Align.START));
        out.addAll(rows.children().subList(1, rows.children().size()));
        return new Element.Box(new Element.Flow(false, out, rows.gap(), rows.cross()), card.style());
    }

    private static Element caption(Element.Text label) {
        StringBuilder words = new StringBuilder();
        label.spans().forEach(span -> words.append(span.text()));
        return Ui.flat(Span.of(words.toString(), ThemeTokens.HUD_LABEL));
    }
}
