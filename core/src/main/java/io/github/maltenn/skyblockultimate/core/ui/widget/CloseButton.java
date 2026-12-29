package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.Objects;

/**
 * The one way out of every sheet of ours: a 20 x 20 drawn cross at the top right. Esc does the same
 * (design-language.md 9.12). It acts as the button comes up again: on the press the release would
 * go to whatever stands behind the sheet.
 */
public final class CloseButton extends Component {
    public static final float SIZE = 20;
    /** From the sheet's right edge to the button's. */
    public static final float INSET = 6;

    /** A page with this button; the screen that shows it says how it closes. */
    public interface Host {
        CloseButton closeButton();

        /** Where the page's sheet is at rest: what comes into view when it opens. */
        Rect sheetBounds();
    }

    private Runnable action = () -> { };
    private boolean pressed;

    public void onClose(Runnable value) {
        action = Objects.requireNonNull(value);
    }

    /** Places it at the sheet's right edge, centred on {@code middle}, and returns where it begins. */
    public float place(Rect sheet, float middle, UiContext ctx) {
        float x = sheet.right() - INSET - SIZE;
        setBounds(new Rect(x, Math.round(middle - SIZE / 2), SIZE, SIZE), ctx);
        return x;
    }

    @Override
    public Role role() {
        return Role.BUTTON;
    }

    @Override
    public String label() {
        return "Close";
    }

    @Override
    public boolean focusable() {
        return true;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(SIZE), c.clampHeight(SIZE));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (event.button() != PointerEvent.LEFT) {
            return false;
        }
        pressed = true;
        repaint();
        return true;
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        boolean closes = pressed && bounds().contains(event.x(), event.y());
        pressed = false;
        repaint();
        if (closes) {
            action.run();
        }
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
            action.run();
            return true;
        }
        return false;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        Theme theme = ctx.theme();
        paint(out, theme, b, isHovered());
        if (focusVisible()) {
            Marks.focusRing(out, theme, b.x() + 2, b.y() + 2, b.width() - 4, b.height() - 4,
                    theme.number(ThemeTokens.RADIUS, 3));
        }
    }

    /** The cross alone, for a screen that draws without components. It warms to red under the pointer. */
    public static void paint(Painter out, Theme theme, Rect b, boolean hovered) {
        if (hovered) {
            out.fillRect(b.x() + 2, b.y() + 2, b.width() - 4, b.height() - 4, theme.number(ThemeTokens.RADIUS, 3),
                    theme.color(ThemeTokens.DANGER) & 0x00FFFFFF | 0x38000000);
        }
        Marks.cross(out, Math.round(b.centerX() - 3.5f), Math.round(b.centerY() - 3.5f), 7,
                theme.color(hovered ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
    }
}
