package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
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
        return step >= 1 && step == Math.rint(step) ? Long.toString(Math.round(value))
                : String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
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

    private void setFromX(float x) {
        Rect b = bounds();
        double t = b.width() <= 0 ? 0 : (x - b.x()) / b.width();
        setValue(min + Math.max(0, Math.min(1, t)) * (max - min));
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (!enabled()) {
            return false;
        }
        double amount = event.shift() ? step * 10 : step;
        switch (event.key()) {
            case LEFT, DOWN -> setValue(value - amount);
            case RIGHT, UP -> setValue(value + amount);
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
        Rect b = bounds();
        var theme = ctx.theme();
        float t = (float) ((value - min) / (max - min));
        float trackY = b.y() + b.height() / 2 - 1;
        // design-language.md 6.2: flat accent fill (never the gradient) on a quiet track.
        boolean on = enabled();
        out.fillRect(b.x(), trackY, b.width(), 2, 1,
                theme.color(on ? ThemeTokens.SURFACE_SELECTED : ThemeTokens.SURFACE_SUNKEN));
        out.fillRect(b.x(), trackY, b.width() * t, 2, 1,
                theme.color(on ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED));
        float knobX = b.x() + t * (b.width() - 4);
        float small = theme.number(ThemeTokens.RADIUS_SMALL, 0);
        // Round 2: the thumb is lit, with a 1 px shadow under it.
        if (on) {
            out.shadow(knobX, b.y(), 4, b.height(), small, 1, 1,
                    theme.color(ThemeTokens.SHADOW) & 0x00FFFFFF | 0x4D000000);
        }
        int thumb = theme.color(!on ? ThemeTokens.TEXT_DISABLED
                : isHovered() || isFocused() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        out.fillGradient(knobX, b.y(), 4, b.height(), small, Colors.mix(thumb, 0xFFFFFFFF, 0.35f), thumb, 0.45f,
                Colors.mix(thumb, 0xFF000000, 0.12f));
        if (isFocused()) {
            out.strokeRect(knobX - 1, b.y() - 1, 6, b.height() + 2, 1, small + 1, theme.color(ThemeTokens.FOCUS_GAP));
            out.strokeRect(knobX - 2, b.y() - 2, 8, b.height() + 4, 1, small + 2, theme.color(ThemeTokens.FOCUS_RING));
        }
    }
}
