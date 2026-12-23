package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.function.Supplier;

/** Shows what is chosen, or what to do while nothing is, and opens the list to choose from. */
final class PickButton extends Component {
    private final String label;
    private final Supplier<String> value;
    private final String empty;
    private final Runnable open;

    PickButton(String label, Supplier<String> value, String empty, Runnable open) {
        this.label = label;
        this.value = value;
        this.empty = empty;
        this.open = open;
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
    public String valueText() {
        return value.get().isEmpty() ? empty : value.get();
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(ctx.measurer().width(valueText(), TextStyle.BODY) + 18), c.clampHeight(16));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return event.button() == PointerEvent.LEFT;
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        if (bounds().contains(event.x(), event.y())) open.run();
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
        open.run();
        return true;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        Surfaces.fill(out, theme, isHovered() ? Surfaces.Kind.ROW_HOVER : Surfaces.Kind.RAISED, b.x(), b.y(), b.width(), b.height(),
                Surfaces.round(theme, 2), theme.color(isHovered() ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED));
        boolean none = value.get().isEmpty();
        out.text(Marks.fit(ctx, valueText(), b.width() - 17, TextStyle.BODY), b.x() + 5, b.y() + 4, TextStyle.BODY,
                theme.color(none ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT), TextShadow.NONE);
        Marks.chevron(out, b.right() - 8, b.y() + 5.5f, false, theme.color(ThemeTokens.TEXT_MUTED));
        if (focusVisible()) Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), Surfaces.round(theme, 2));
    }
}
