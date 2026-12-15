package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.Locale;
import java.util.function.DoubleConsumer;

/**
 * A number between a minimum and maximum, snapped to a step. Drag or click to set; arrow keys move
 * one step (Shift: ten), Home and End jump to the ends.
 */
public final class Slider extends Component {
    static final float WIDTH = 100;
    static final float HEIGHT = 12;

    private final String text;
    private final double min;
    private final double max;
    private final double step;
    private final DoubleConsumer onChange;
    private double value;
    private boolean showValue;
    private float valueWidth;

    public Slider(String text, double min, double max, double step, double initial, DoubleConsumer onChange) {
        if (!(max > min) || !(step > 0)) {
            throw new IllegalArgumentException("need min < max and a positive step");
        }
        this.text = text;
        this.min = min;
        this.max = max;
        this.step = step;
        this.onChange = onChange;
        this.value = snap(initial);
    }

    public double value() {
        return value;
    }

    /**
     * Shows the value at the right in a column sized for the widest value, the track before it
     * (design-language.md 6.2, slider in a list row); the whole width is the control.
     */
    public Slider showValue() {
        showValue = true;
        return this;
    }

    /** The track's area: the whole control, or the part before the value column. */
    public Rect track() {
        Rect b = bounds();
        float w = showValue ? Math.max(24, b.width() - valueWidth - 8) : b.width();
        return new Rect(b.x(), b.y(), w, b.height());
    }

    private String format(double v) {
        return step >= 1 && step == Math.rint(step) ? Long.toString(Math.round(v))
                : String.format(Locale.ROOT, "%.2f", v);
    }

    public void setValue(double newValue) {
        double snapped = snap(newValue);
        if (snapped != value) {
            value = snapped;
            onChange.accept(value);
            repaint();
        }
    }

    private double snap(double v) {
        double clamped = Math.max(min, Math.min(max, v));
        double snapped = min + Math.round((clamped - min) / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }

    @Override
    public Role role() {
        return Role.SLIDER;
    }

    @Override
    public String label() {
        return text;
    }

    @Override
    public String valueText() {
        return format(value);
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        if (showValue) {
            measureValue(ctx);
            return new Size(c.clampWidth(ctx.theme().number(ThemeTokens.SEGMENTED_WIDTH, 116)), c.clampHeight(16));
        }
        return new Size(c.clampWidth(WIDTH), c.clampHeight(HEIGHT));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (!enabled() || event.button() != PointerEvent.LEFT) {
            return false;
        }
        setFromX(event.x());
        return true;
    }

    @Override
    public void onPointerDrag(PointerEvent event) {
        setFromX(event.x());
    }

    private void measureValue(UiContext ctx) {
        var m = ctx.measurer();
        valueWidth = Math.max(m.width(format(min), TextStyle.MEDIUM), m.width(format(max), TextStyle.MEDIUM));
    }

    private void setFromX(float x) {
        Rect b = track();
        float thumb = 4;
        double t = b.width() <= thumb ? 0 : (x - b.x() - thumb / 2) / (b.width() - thumb);
        setValue(min + Math.max(0, Math.min(1, t)) * (max - min));
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (!enabled()) {
            return false;
        }
        double amount = event.shift() ? step * 10 : step;
        switch (event.key()) {
            case LEFT -> setValue(value - amount);
            case RIGHT -> setValue(value + amount);
            case HOME -> setValue(min);
            case END -> setValue(max);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        if (showValue) {
            measureValue(ctx);
        }
        Rect b = track();
        var theme = ctx.theme();
        float t = (float) ((value - min) / (max - min));
        float trackY = Math.round(b.y() + b.height() / 2) - 1;
        // design-language.md 6.2: flat accent fill (never the gradient) on a quiet track with a
        // faint inner shade.
        boolean on = enabled();
        out.fillRect(b.x(), trackY, b.width(), 2, 1,
                theme.color(on ? ThemeTokens.SURFACE_SELECTED : ThemeTokens.SURFACE_SUNKEN));
        out.fillRect(b.x(), trackY, b.width(), 0.5f, 0, theme.color(ThemeTokens.SHADOW) & 0x00FFFFFF | 0x33000000);
        float thumbW = 4;
        float thumbH = Math.min(10, b.height());
        float knobX = b.x() + t * (b.width() - thumbW);
        out.fillRect(b.x(), trackY, knobX - b.x() + thumbW / 2, 2, 1,
                theme.color(on ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED));
        float knobY = Math.round(b.y() + (b.height() - thumbH) / 2);
        float small = theme.number(ThemeTokens.RADIUS_SMALL, 0);
        // Round 2: the thumb is lit, with a 1 px shadow under it.
        if (on) {
            out.shadow(knobX, knobY, thumbW, thumbH, small, 1, 1,
                    theme.color(ThemeTokens.SHADOW) & 0x00FFFFFF | 0x4D000000);
        }
        boolean hot = isHovered() || isFocused() || parent() != null && parent().hoverWithin();
        int thumb = theme.color(!on ? ThemeTokens.TEXT_DISABLED : hot ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        out.fillGradient(knobX, knobY, thumbW, thumbH, small, Colors.mix(thumb, 0xFFFFFFFF, 0.35f), thumb, 0.45f,
                Colors.mix(thumb, 0xFF000000, 0.12f));
        if (focusVisible()) {
            Marks.focusRing(out, theme, knobX, knobY, thumbW, thumbH, small);
        }
        if (showValue) {
            Rect all = bounds();
            String shown = format(value);
            var m = ctx.measurer();
            float vw = m.width(shown, TextStyle.MEDIUM);
            float ty = Math.round(all.y() + (all.height() - m.lineHeight(TextStyle.MEDIUM)) / 2);
            out.text(shown, Math.round(all.right() - vw), ty, TextStyle.MEDIUM,
                    theme.color(on ? ThemeTokens.TEXT : ThemeTokens.TEXT_DISABLED), TextShadow.NONE);
        }
    }
}
