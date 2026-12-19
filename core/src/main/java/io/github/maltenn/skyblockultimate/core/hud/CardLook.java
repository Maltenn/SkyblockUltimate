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
        float size = rows.children().size() > 1 ? ICON_SIZE : SMALL_ICON;
        int tint = 0xFF000000 | icon.rgb();
        var tile = new Element.Box(new Element.ItemIcon(icon.item(), size),
                new BoxStyle(ColorRef.argb(Colors.mix(0xFF0B0C20, tint, 0.24f)),
                        ColorRef.argb(Colors.mix(0xFF0B0C20, tint, 0.5f)), 1, 0, Insets.all(TILE_PAD - 1), 0, 0, 0));
        return new Element.Box(new Element.Flow(true, List.of(tile, new Element.Flex(rows, 1)), 5, Align.CENTER),
                BoxStyle.HUD_PANEL.withPadding(new Insets(2, 2, 5, 2)));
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
