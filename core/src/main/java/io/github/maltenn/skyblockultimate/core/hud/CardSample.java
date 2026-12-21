package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Theme;

/** Draws a card with made-up rows exactly as {@link HudRuntime} would draw it, for the setup tour. */
public final class CardSample {
    private CardSample() {
    }

    /** Records {@code card} closed, with its top-left corner at the origin, and returns its size. */
    public static Size record(Element.Box card, Id widget, CardLook look, Theme theme, TextMeasurer measure, DrawList out) {
        ElementLayout layout = new ElementLayout(measure, look.single() ? 1 : Ui.DEFAULT_ROWS, false);
        LayoutNode node = layout.layout(look.apply(layout.folded(card), widget, false), Constraints.UNBOUNDED);
        layout.paint(node, 0, 0, theme, out);
        return new Size(node.width(), node.height());
    }
}
