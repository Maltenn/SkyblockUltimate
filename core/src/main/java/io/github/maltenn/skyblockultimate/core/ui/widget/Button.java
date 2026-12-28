package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.function.Consumer;

/** A push button. Activated by a click inside it, or Enter or Space while focused. */
public final class Button extends Component {
    static final float PAD_X = 6;
    static final float PAD_Y = 4;

    private String text;
    private final Runnable action;
    private boolean pressed;
    private Feel feel;
    private Consumer<Boolean> held;
    private boolean primary;

    public Button(String text, Runnable action) {
        this.text = text;
        this.action = action;
    }

    /**
     * Makes it a button to hold: {@code value} hears true as the pointer goes down and false as it comes up, wherever
     * that is. With the keyboard, which cannot hold it, the action runs on each press instead.
     */
    public Button held(Consumer<Boolean> value) {
        held = value;
        return this;
    }

    public void setText(String value) {
        text = value;
    }

    /** Makes it the main thing to do on its sheet: in the accent, and at most one a sheet. */
    public Button primary() {
        primary = true;
        return this;
    }

    public boolean isPrimary() {
        return primary;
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
        if (feel != null) {
            feel.press();
        }
        if (held != null) {
            held.accept(true);
        }
        repaint();
        return true;
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        boolean fire = held == null && pressed && bounds().contains(event.x(), event.y());
        boolean let = held != null && pressed;
        pressed = false;
        if (feel != null) {
            feel.release();
        }
        repaint();
        if (let) {
            held.accept(false);
        }
        if (fire) {
            action.run();
        }
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (enabled() && (event.key() == Key.ENTER
                || event.key() == Key.SPACE)) {
            if (feel != null) {
                feel.tap();
                repaint();
            }
            action.run();
            return true;
        }
        return false;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        // design-language.md 6.2, secondary button, blocky since round 8: a face on a dark base that
        // rises under the pointer, sinks when pressed and springs back. A theme that is not blocky
        // (Classic's own HUD) draws the flat fill.
        if (feel == null) {
            feel = new Feel(ctx.clock());
        }
        if (feel.update(enabled() && isHovered())) {
            repaint();
        }
        float top = b.y();
        float faceH = b.height();
        boolean down = feel.pressed();
        if (enabled() && Surfaces.blocky(theme)) {
            Surfaces.Kind kind = primary ? Surfaces.Kind.ACCENT : down ? Surfaces.Kind.SELECTED : Surfaces.Kind.RAISED;
            int fill = primary ? theme.color(down ? ThemeTokens.ACCENT_PRESSED : feel.light() > 0.5f
                    ? ThemeTokens.ACCENT_HOVER : ThemeTokens.ACCENT) : down ? theme.color(ThemeTokens.SURFACE_SELECTED) : Colors.mix(
                    theme.color(ThemeTokens.SURFACE_RAISED), theme.color(ThemeTokens.SURFACE_HOVER), feel.light());
            top = Surfaces.control(out, theme, kind, b.x(), b.y(), b.width(), b.height(), Surfaces.BUTTON_DEPTH,
                    feel.offset(Surfaces.pixel(theme)), fill);
            faceH -= Surfaces.BUTTON_DEPTH;
        } else if (enabled()) {
            out.fillRect(b.x(), b.y(), b.width(), b.height(), ctx.radius(), theme.color(primary
                    ? ThemeTokens.ACCENT : pressed ? ThemeTokens.SURFACE_SELECTED : isHovered() ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED));
        }
        if (focusVisible()) {
            Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), ctx.radius());
        }
        float tw = ctx.measurer().width(text, false);
        ColorRef label = !enabled() ? ThemeTokens.TEXT_DISABLED : primary ? ThemeTokens.TEXT_ON_ACCENT
                : pressed || isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY;
        out.text(text, b.x() + (b.width() - tw) / 2, top + (faceH - ctx.measurer().lineHeight()) / 2, 1,
                theme.color(label), false, TextShadow.NONE);
    }
}
