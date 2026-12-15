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
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * One of a few values: the label on the left, the value on the right in the accent colour. A
 * click or Enter, Space and Right go to the next value; a right click and Left go back.
 */
public final class Choice extends Component {
    private final String text;
    private final List<String> options;
    private final Consumer<String> onChange;
    private int index;

    public Choice(String text, List<String> options, String initial, Consumer<String> onChange) {
        this.text = Objects.requireNonNull(text);
        this.options = List.copyOf(options);
        if (this.options.isEmpty()) {
            throw new IllegalArgumentException("a choice needs options");
        }
        this.onChange = Objects.requireNonNull(onChange);
        this.index = Math.max(0, this.options.indexOf(initial));
    }

    public String value() {
        return options.get(index);
    }

    private void step(int by) {
        index = Math.floorMod(index + by, options.size());
        onChange.accept(value());
        repaint();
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
    public String valueText() {
        return value();
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        float widest = 0;
        for (String o : options) {
            widest = Math.max(widest, ctx.measurer().width(o, false));
        }
        return new Size(c.clampWidth(ctx.measurer().width(text, false) + 12 + widest + 12),
                c.clampHeight(ctx.measurer().lineHeight() + 4));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (!enabled()) {
            return false;
        }
        step(event.button() == PointerEvent.LEFT ? 1 : -1);
        return true;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (!enabled()) {
            return false;
        }
        if (event.key() == Key.ENTER || event.key() == Key.SPACE || event.key() == Key.RIGHT) {
            step(1);
            return true;
        }
        if (event.key() == Key.LEFT) {
            step(-1);
            return true;
        }
        return false;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        float ty = b.y() + (b.height() - ctx.measurer().lineHeight()) / 2;
        out.text(text, b.x(), ty, 1, theme.color(enabled() ? ThemeTokens.TEXT : ThemeTokens.TEXT_DISABLED), false,
                TextShadow.NONE);
        String shown = value() + " ›";
        float vw = ctx.measurer().width(shown, false);
        out.text(shown, b.x() + b.width() - vw, ty, 1,
                theme.color(!enabled() ? ThemeTokens.TEXT_DISABLED
                        : isHovered() || isFocused() ? ThemeTokens.TEXT : ThemeTokens.ACCENT_TEXT), false,
                TextShadow.NONE);
        if (focusVisible()) {
            out.strokeRect(b.x() - 2, b.y(), b.width() + 4, b.height(), 1, ctx.radius(), theme.color(ThemeTokens.FOCUS_RING));
        }
    }
}
