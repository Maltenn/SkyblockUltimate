package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;

/** One line of text. */
public final class Label extends Component {
    private String text;
    private ColorRef color = ThemeTokens.TEXT;

    public Label(String text) {
        this.text = text;
    }

    public Label color(ColorRef value) {
        color = value;
        return this;
    }

    public void setText(String value) {
        if (!value.equals(text)) {
            text = value;
            relayout();
        }
    }

    @Override
    public Role role() {
        return Role.LABEL;
    }

    @Override
    public String label() {
        return text;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(ctx.measurer().width(text, false)), c.clampHeight(ctx.measurer().lineHeight()));
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        float y = b.y() + (b.height() - ctx.measurer().lineHeight()) / 2;
        out.text(text, b.x(), y, 1, ctx.theme().color(color), false, TextShadow.NONE);
    }
}
