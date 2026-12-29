package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.DropShadow;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.List;

/** Draws a card with made-up rows exactly as {@link HudRuntime} would draw it, for the setup tour. */
public final class CardSample {
    private CardSample() {
    }

    /** Records {@code card} closed, with its top-left corner at the origin, and returns its size. */
    public static Size record(Element.Box card, Id widget, CardLook look, int dropShadow, Theme theme, TextMeasurer measure,
                              DrawList out) {
        ElementLayout layout = new ElementLayout(measure, look.single() ? 1 : Ui.DEFAULT_ROWS, false);
        LayoutNode node = layout.layout(look.apply(layout.folded(card), widget, false), Constraints.UNBOUNDED);
        if (look == CardLook.BARE) {
            DropShadow.cast(layout, node, 0, 0, theme, out, dropShadow);
        }
        layout.paint(node, 0, 0, theme, out);
        return new Size(node.width(), node.height());
    }

    /** Records an element that is no card, such as {@link Element.Reveal}. */
    public static Size plain(Element element, Theme theme, TextMeasurer measure, boolean gameFont, DrawList out) {
        ElementLayout layout = new ElementLayout(measure, Ui.DEFAULT_ROWS, gameFont);
        LayoutNode node = layout.layout(element, Constraints.UNBOUNDED);
        layout.paint(node, 0, 0, theme, out);
        return new Size(node.width(), node.height());
    }

    /** Records {@code cards} as one docked panel ({@link Dock}) of at least {@code width}, its corner at the origin. */
    public static Size docked(List<Element.Box> cards, List<Id> widgets, CardLook look, int dropShadow, Theme theme, TextMeasurer measure, float width,
                              DrawList out) {
        ElementLayout layout = new ElementLayout(measure, look.single() ? 1 : Ui.DEFAULT_ROWS, false);
        List<Element.Box> parts = new ArrayList<>();
        float wide = width;
        for (int i = 0; i < cards.size(); i++) {
            Element.Box box = look.apply(layout.folded(cards.get(i)), widgets.get(i), false, true);
            Element.Box bare = new Element.Box(box.child(), box.style().withBackground(null).withBorder(null, 0));
            parts.add(bare);
            wide = Math.max(wide, layout.layout(bare, Constraints.UNBOUNDED).width());
        }
        List<LayoutNode> nodes = new ArrayList<>();
        float high = (parts.size() - 1) * Dock.LINE;
        for (Element.Box part : parts) {
            LayoutNode node = layout.layout(part, new Constraints(wide, Float.POSITIVE_INFINITY, 0, Float.POSITIVE_INFINITY));
            nodes.add(node);
            high += node.height();
        }
        float radius = Surfaces.hudRadius(theme);
        if (look.panel()) {
            Surfaces.fill(out, theme, Surfaces.Kind.HUD, 0, 0, wide, high, radius, theme.color(ThemeTokens.HUD_BACKGROUND));
            Surfaces.hudEdge(out, theme, 0, 0, wide, high, radius, theme.color(ThemeTokens.HUD_BORDER));
        }
        float y = 0;
        for (LayoutNode node : nodes) {
            if (y > 0) {
                if (look.panel()) {
                    out.fillRect(0, y, wide, Dock.LINE, 0, Surfaces.hudDivider(theme));
                }
                y += Dock.LINE;
            }
            if (look == CardLook.BARE) {
                DropShadow.cast(layout, node, 0, y, theme, out, dropShadow);
            }
            layout.paint(node, 0, y, theme, out);
            y += node.height();
        }
        return new Size(wide, high);
    }
}
