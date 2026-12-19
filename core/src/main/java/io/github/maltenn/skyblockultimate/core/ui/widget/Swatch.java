package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import java.util.Locale;
import java.util.OptionalInt;

/**
 * A small rounded square showing a colour, next to a colour's text field, so a setting like
 * {@code FFFF5555} reads as "red" at a glance. Transparent colours sit on a two-tone check so
 * their alpha shows.
 */
public final class Swatch extends Component {
    public static final float SIZE = 12;

    private int argb;

    public Swatch(int argb) {
        this.argb = argb;
    }

    public void setColor(int value) {
        if (value != argb) {
            argb = value;
            repaint();
        }
    }

    public int color() {
        return argb;
    }

    @Override
    public Role role() {
        return Role.LABEL;
    }

    @Override
    public String valueText() {
        return String.format(Locale.ROOT, "#%08X", argb);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(SIZE), c.clampHeight(SIZE));
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        float y = b.y() + (b.height() - SIZE) / 2;
        float r = Surfaces.round(ctx.theme(), ctx.theme().number(ThemeTokens.RADIUS_SMALL, 0) + 1);
        if (argb >>> 24 != 0xFF) {
            float h = SIZE / 2;
            out.fillRect(b.x(), y, SIZE, SIZE, r, 0xFFCCCCCC);
            out.fillRect(b.x(), y, h, h, 0, 0xFF888888);
            out.fillRect(b.x() + h, y + h, h, h, 0, 0xFF888888);
        }
        out.fillRect(b.x(), y, SIZE, SIZE, r, argb);
        out.strokeRect(b.x(), y, SIZE, SIZE, 1, r, ctx.theme().color(ThemeTokens.BORDER));
    }

    /** {@code AARRGGBB} or {@code RRGGBB} hex (with or without {@code #}) as a colour, if it is one. */
    public static OptionalInt parse(String text) {
        String t = text.strip();
        if (t.startsWith("#")) {
            t = t.substring(1);
        }
        if (!t.matches("[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8}")) {
            return OptionalInt.empty();
        }
        long v = Long.parseLong(t, 16);
        return OptionalInt.of((int) (t.length() == 6 ? v | 0xFF000000L : v));
    }
}
