package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import java.util.ArrayList;
import java.util.List;

/**
 * Children in a row or column, with padding, a gap and an optional background. Children are
 * stretched across the panel; along the main axis each gets its measured size.
 */
public final class Panel extends Component {
    private final boolean horizontal;
    private final List<Component> children = new ArrayList<>();
    private Insets padding = Insets.NONE;
    private float gap = -1;
    private ColorRef background;

    private Panel(boolean horizontal) {
        this.horizontal = horizontal;
    }

    public static Panel column() {
        return new Panel(false);
    }

    public static Panel row() {
        return new Panel(true);
    }

    public Panel add(Component child) {
        children.add(adopt(child));
        relayout();
        return this;
    }

    public Panel padding(Insets value) {
        padding = value;
        return this;
    }

    /** Gap between children; negative uses the theme's spacing. */
    public Panel gap(float value) {
        gap = value;
        return this;
    }

    public Panel background(ColorRef value) {
        background = value;
        return this;
    }

    @Override
    public List<Component> children() {
        return children;
    }

    private float gap(UiContext ctx) {
        return gap >= 0 ? gap : ctx.spacing();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        Constraints inner = c.deflate(padding.horizontal(), padding.vertical()).loosen();
        float main = 0;
        float cross = 0;
        for (Component child : children) {
            Size s = child.measure(ctx, inner);
            main += horizontal ? s.width() : s.height();
            cross = Math.max(cross, horizontal ? s.height() : s.width());
        }
        main += Math.max(0, children.size() - 1) * gap(ctx);
        float w = (horizontal ? main : cross) + padding.horizontal();
        float h = (horizontal ? cross : main) + padding.vertical();
        return new Size(c.clampWidth(w), c.clampHeight(h));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float x = b.x() + padding.left();
        float y = b.y() + padding.top();
        float innerW = Math.max(0, b.width() - padding.horizontal());
        float innerH = Math.max(0, b.height() - padding.vertical());
        Constraints inner = Constraints.loose(innerW, innerH);
        for (Component child : children) {
            Size s = child.measure(ctx, inner);
            if (horizontal) {
                child.setBounds(new Rect(x, y, s.width(), innerH), ctx);
                x += s.width() + gap(ctx);
            } else {
                child.setBounds(new Rect(x, y, innerW, s.height()), ctx);
                y += s.height() + gap(ctx);
            }
        }
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        if (background != null) {
            Surfaces.Kind kind = Surfaces.kindOf(background);
            if (kind != null) {
                Surfaces.fill(out, ctx.theme(), kind, b.x(), b.y(), b.width(), b.height(), ctx.radius(),
                        ctx.theme().color(background));
            } else {
                out.fillRect(b.x(), b.y(), b.width(), b.height(), ctx.radius(), ctx.theme().color(background));
            }
        }
        for (Component child : children) {
            child.paint(out, ctx);
        }
    }
}
