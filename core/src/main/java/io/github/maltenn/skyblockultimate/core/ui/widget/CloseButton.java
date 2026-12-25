package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.Objects;

/**
 * The one way out of every sheet of ours: a 20 x 20 drawn cross at the top right. Esc does the same
 * (design-language.md 9.12).
 */
public final class CloseButton extends Component {
    public static final float SIZE = 20;
    /** From the sheet's right edge to the button's. */
    public static final float INSET = 6;

    /** A page with this button; the screen that shows it says how it closes. */
    public interface Host {
        CloseButton closeButton();
    }

    private Runnable action = () -> { };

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
        action.run();
        return true;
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
        float radius = theme.number(ThemeTokens.RADIUS, 3);
        if (isHovered()) {
            Surfaces.fill(out, theme, Surfaces.Kind.HOVER, b.x() + 2, b.y() + 2, b.width() - 4, b.height() - 4, radius,
                    theme.color(ThemeTokens.SURFACE_HOVER));
        }
        Marks.cross(out, Math.round(b.centerX() - 3.5f), Math.round(b.centerY() - 3.5f), 7,
                theme.color(isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
        if (focusVisible()) {
            Marks.focusRing(out, theme, b.x() + 2, b.y() + 2, b.width() - 4, b.height() - 4, radius);
        }
    }
}
