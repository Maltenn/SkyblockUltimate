package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;

/** A small cross that takes something away. */
final class CrossButton extends Component {
    private final String label;
    private final Runnable action;

    CrossButton(String label, Runnable action) {
        this.label = label;
        this.action = action;
    }

    @Override
    public Role role() {
        return Role.BUTTON;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(14), c.clampHeight(16));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return event.button() == PointerEvent.LEFT;
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        if (bounds().contains(event.x(), event.y())) action.run();
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
        action.run();
        return true;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        if (isHovered()) {
            Surfaces.fill(out, theme, Surfaces.Kind.ROW_HOVER, b.x(), b.y() + 1, b.width(), 14, Surfaces.round(theme, 2),
                    theme.color(ThemeTokens.SURFACE_HOVER));
        }
        Marks.cross(out, b.x() + 4, b.y() + 5, 6, theme.color(isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
        if (focusVisible()) Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), Surfaces.round(theme, 2));
    }
}
