package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import java.util.List;
import java.util.Objects;

/**
 * A centred card: a header at its own height and a body that fills the rest, at most
 * {@code maxWidth} wide, on the theme's surface. Made for full-screen pages such as settings.
 */
public final class FillColumn extends Component {
    private final Component header;
    private final Component body;
    private final float maxWidth;
    private final float margin;

    public FillColumn(Component header, Component body, float maxWidth, float margin) {
        this.header = adopt(Objects.requireNonNull(header));
        this.body = adopt(Objects.requireNonNull(body));
        this.maxWidth = maxWidth;
        this.margin = margin;
    }

    @Override
    public List<Component> children() {
        return List.of(header, body);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(maxWidth), c.clampHeight(Float.MAX_VALUE));
    }

    /** The card's area inside the screen. */
    public Rect card() {
        Rect b = bounds();
        float w = Math.min(maxWidth, Math.max(0, b.width() - 2 * margin));
        return new Rect(b.x() + (b.width() - w) / 2, b.y() + margin, w, Math.max(0, b.height() - 2 * margin));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect card = card();
        float pad = ctx.spacing() + 2;
        float innerW = Math.max(0, card.width() - 2 * pad);
        Size h = header.measure(ctx, Constraints.loose(innerW, card.height()));
        header.setBounds(new Rect(card.x() + pad, card.y() + pad, innerW, h.height()), ctx);
        float top = card.y() + pad + h.height() + pad;
        body.setBounds(new Rect(card.x() + pad, top, innerW, Math.max(0, card.y() + card.height() - pad - top)), ctx);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect card = card();
        // The frontmost sheet of the screen (section 6.3): shadow, light, grain, signature highlight, glass edge.
        Surfaces.sheet(out, ctx.theme(), card.x(), card.y(), card.width(), card.height(),
                ctx.theme().number(ThemeTokens.RADIUS_LARGE, ctx.radius()), ctx.theme().color(ThemeTokens.SURFACE), true);
        header.paint(out, ctx);
        body.paint(out, ctx);
    }
}
