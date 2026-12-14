package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;

/** A push button. Activated by a click inside it, or Enter or Space while focused. */
public final class Button extends Component {
    static final float PAD_X = 6;
    static final float PAD_Y = 4;

    private final String text;
    private final Runnable action;
    private boolean pressed;

    public Button(String text, Runnable action) {
        this.text = text;
        this.action = action;
    }

    @Override
    public Role role() {
        return Role.BUTTON;
    }

    @Override
    public String label() {
        return text;
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(ctx.measurer().width(text, false) + 2 * PAD_X),
                c.clampHeight(ctx.measurer().lineHeight() + 2 * PAD_Y));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (!enabled() || event.button() != PointerEvent.LEFT) {
            return false;
        }
        pressed = true;
        repaint();
        return true;
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        boolean fire = pressed && bounds().contains(event.x(), event.y());
        pressed = false;
        repaint();
        if (fire) {
            action.run();
        }
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (enabled() && (event.key() == Key.ENTER
                || event.key() == Key.SPACE)) {
            action.run();
            return true;
        }
        return false;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        int fill = theme.color(pressed || isHovered() ? ThemeTokens.SURFACE_RAISED : ThemeTokens.SURFACE);
        out.fillRect(b.x(), b.y(), b.width(), b.height(), ctx.radius(), fill);
        out.strokeRect(b.x(), b.y(), b.width(), b.height(), 1, ctx.radius(),
                theme.color(isFocused() ? ThemeTokens.FOCUS_RING : ThemeTokens.BORDER));
        float tw = ctx.measurer().width(text, false);
        out.text(text, b.x() + (b.width() - tw) / 2, b.y() + (b.height() - ctx.measurer().lineHeight()) / 2, 1,
                theme.color(enabled() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED), false, TextShadow.NONE);
    }
}
