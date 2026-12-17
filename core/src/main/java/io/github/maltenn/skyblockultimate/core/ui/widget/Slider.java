package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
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
        // At least three digits wide, so sliders stacked in one list keep their tracks the same
        // length whatever their range (round 7).
        valueWidth = Math.max(m.width("000", TextStyle.MEDIUM),
                Math.max(m.width(format(min), TextStyle.MEDIUM), m.width(format(max), TextStyle.MEDIUM)));
    }

    private void setFromX(float x) {
        Rect b = track();
        // The knob's centre travels inside the track by half the knob each side (4 px).
        float inset = 4;
        double t = b.width() <= 2 * inset ? 0 : (x - b.x() - inset) / (b.width() - 2 * inset);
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

    /**
     * The smooth slider (Overhaul, round 6: no pixel edges next to smooth text): a 4 px pill track,
     * the flat accent fill and a round lit knob with a soft shadow, a little larger when hot.
     */
    private void paintSmooth(DrawList out, Theme theme, Rect b, float t, boolean on, boolean hot) {
        float knob = hot && on ? 11 : 10;
        float trackH = 4;
        float trackY = b.y() + (b.height() - trackH) / 2;
        float inset = 4;
        float left = b.x() + inset;
        float width = Math.max(1, b.width() - 2 * inset);
        float cx = left + t * width;
        float cy = b.y() + b.height() / 2;
        out.fillRect(left - 2, trackY, width + 4, trackH, trackH / 2,
                theme.color(on ? ThemeTokens.SURFACE_SELECTED : ThemeTokens.SURFACE_SUNKEN));
        if (cx - left + 2 > 0.5f) {
            out.fillRect(left - 2, trackY, cx - left + 2, trackH, trackH / 2,
                    theme.color(on ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED));
        }
        float kx = cx - knob / 2;
        float ky = cy - knob / 2;
        if (on) {
            int glow = theme.color(ThemeTokens.GLOW);
            if (hot && glow >>> 24 != 0) {
                out.shadow(kx, ky, knob, knob, knob / 2, 4, 0, glow);
            }
            out.shadow(kx, ky, knob, knob, knob / 2, 2, 1, theme.color(ThemeTokens.SHADOW) & 0x00FFFFFF | 0x59000000);
        }
        int face = on ? 0xFFF4F4FF : theme.color(ThemeTokens.TEXT_DISABLED);
        out.fillGradient(kx, ky, knob, knob, knob / 2, face, Colors.mix(face, 0xFF000000, 0.04f), 0.5f,
                Colors.mix(face, 0xFF000000, 0.14f));
        if (on) {
            out.fillRect(cx - 1.5f, cy - 1.5f, 3, 3, 1.5f, theme.color(ThemeTokens.ACCENT));
        }
        if (focusVisible()) {
            Marks.focusRing(out, theme, kx, ky, knob, knob, knob / 2);
        }
    }

    /**
     * The pixel slider (Lite, round 6): a pressed-in 4 px well with the accent in it and a square
     * bevelled handle that moves a whole pixel at a time, like the game's own option sliders.
     */
    private void paintPixel(DrawList out, Theme theme, Rect b, float t, boolean on, boolean hot) {
        float knobW = 6;
        float knobH = Math.min(12, b.height());
        float trackH = 4;
        float trackY = Math.round(b.y() + (b.height() - trackH) / 2);
        float x = Math.round(b.x());
        float w = Math.round(b.width());
        out.fillRect(x, trackY, w, trackH, 0, theme.color(ThemeTokens.SURFACE_SUNKEN));
        float kx = Math.round(x + 1 + t * (w - knobW - 2));
        if (on && kx > x) {
            out.fillRect(x, trackY, kx - x + knobW / 2, trackH, 0, theme.color(ThemeTokens.ACCENT));
        }
        Surfaces.bevel(out, theme, x, trackY, w, trackH, true);
        float ky = Math.round(b.y() + (b.height() - knobH) / 2);
        int face = theme.color(!on ? ThemeTokens.SURFACE_SELECTED : hot ? ThemeTokens.SURFACE_HOVER
                : ThemeTokens.SURFACE_RAISED);
        if (on && hot) {
            face = Colors.mix(face, theme.color(ThemeTokens.ACCENT), 0.35f);
        }
        out.strokeRect(kx - 1, ky - 1, knobW + 2, knobH + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(kx, ky, knobW, knobH, 0, face);
        Surfaces.bevel(out, theme, kx, ky, knobW, knobH, false);
        if (focusVisible()) {
            Marks.focusRing(out, theme, kx - 1, ky - 1, knobW + 2, knobH + 2, 0);
        }
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        if (showValue) {
            measureValue(ctx);
        }
        Rect b = track();
        var theme = ctx.theme();
        float t = (float) ((value - min) / (max - min));
        boolean on = enabled();
        boolean hot = isHovered() || isFocused() || parent() != null && parent().hoverWithin();
        if (Surfaces.pixel(theme)) {
            paintPixel(out, theme, b, t, on, hot);
        } else {
            paintSmooth(out, theme, b, t, on, hot);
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
