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
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.Locale;
import java.util.function.DoubleConsumer;

/**
 * A number between a minimum and maximum, snapped to a step. Drag or click to set; arrow keys move
 * one step (Shift: ten), Home and End jump to the ends. A number can be typed too: after a click on
 * the shown value, or whenever the slider has the focus.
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
    private boolean held;
    private boolean dragged;
    /** What the player has typed so far, or null while nobody types. */
    private String typed;
    private static final int LONGEST = 9;
    /** The handle's place along the track: it follows a drag at once and glides to a click or key. */
    private Mover place;
    private Mover grip;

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
            sound(UiSound.SLIDE);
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
        return typed != null && !typed.isEmpty() ? typed : format(value);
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
        if (showValue && valueWidth > 0 && event.x() > track().right() + 4) {
            // On the number itself: type a new one. It used to jump to the largest value.
            typed = "";
            repaint();
            return true;
        }
        typed = null;
        held = true;
        dragged = false;
        setFromX(event.x());
        repaint();
        return true;
    }

    @Override
    public void onPointerDrag(PointerEvent event) {
        if (!held) {
            return;
        }
        dragged = true;
        setFromX(event.x());
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        held = false;
        repaint();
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
        if (typed != null) {
            switch (event.key()) {
                case BACKSPACE -> {
                    type(typed.isEmpty() ? "" : typed.substring(0, typed.length() - 1));
                    return true;
                }
                case ENTER, ESCAPE -> {
                    typed = null;
                    repaint();
                    return true;
                }
                default -> typed = null;
            }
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
    public boolean onChar(int codePoint) {
        if (!enabled()) {
            return false;
        }
        String now = typed == null ? "" : typed;
        boolean digit = codePoint >= '0' && codePoint <= '9';
        boolean minus = codePoint == '-' && min < 0 && now.isEmpty();
        boolean point = (codePoint == '.' || codePoint == ',') && step != Math.rint(step) && now.indexOf('.') < 0;
        if (!digit && !minus && !point) {
            return false;
        }
        if (now.length() < LONGEST) {
            type(now + (point ? '.' : (char) codePoint));
        }
        return true;
    }

    /** A number past an end becomes that end; one that is still too small waits for its next digit. */
    private void type(String text) {
        typed = text;
        repaint();
        double number;
        try {
            number = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return; // nothing yet, or only a minus or a point
        }
        if (number > max || number < min && min < 0) {
            setValue(number);
            typed = format(value);
        } else if (number >= min) {
            setValue(number);
        }
    }

    @Override
    protected void onBlur() {
        if (typed != null) {
            typed = null;
            repaint();
        }
    }

    /**
     * The blocky slider (Lite since round 6, every look since round 8): a pressed-in 4 px well with
     * the accent in it and a square bevelled handle, like the game's own option sliders. The
     * handle stands taller while it is held. Overhaul lights it from above and glows under the pointer.
     */
    private void paintBlocky(DrawList out, Theme theme, Rect b, float t, boolean on, boolean hot) {
        boolean pixel = Surfaces.pixel(theme);
        float knobW = 6;
        float grow = Motion.px(grip.value(), pixel);
        float knobH = Math.min(12, b.height()) + 2 * grow;
        float trackH = 4;
        float trackY = Math.round(b.y() + (b.height() - trackH) / 2);
        float x = Math.round(b.x());
        float w = Math.round(b.width());
        out.fillRect(x, trackY, w, trackH, 0, theme.color(ThemeTokens.SURFACE_SUNKEN));
        float kx = x + 1 + Motion.px(t * (w - knobW - 2), pixel);
        if (on && kx > x) {
            float filled = kx - x + knobW / 2;
            if (pixel) {
                out.fillRect(x, trackY, filled, trackH, 0, theme.color(ThemeTokens.ACCENT));
            } else {
                out.fillGradient(x, trackY, filled, trackH, 0, theme.color(ThemeTokens.ACCENT_TOP),
                        theme.color(ThemeTokens.ACCENT), 0.5f, theme.color(ThemeTokens.ACCENT_BOTTOM));
            }
        }
        Surfaces.bevel(out, theme, x, trackY, w, trackH, true);
        float ky = Math.round(b.y() + (b.height() - 12) / 2) - grow;
        // The handle is light in every look, like the switches' knobs.
        int face = !on ? theme.color(ThemeTokens.SURFACE_SELECTED) : hot ? 0xFFF4F4FF : 0xFFD9DAF5;
        int glow = theme.color(ThemeTokens.GLOW);
        if (!pixel && on && hot && glow >>> 24 != 0) {
            out.shadow(kx, ky, knobW, knobH, 0, 4, 0, glow);
        }
        out.strokeRect(kx - 1, ky - 1, knobW + 2, knobH + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        if (pixel) {
            out.fillRect(kx, ky, knobW, knobH, 0, face);
        } else {
            out.fillGradient(kx, ky, knobW, knobH, 0, face, Colors.mix(face, 0xFF000000, 0.06f), 0.5f,
                    Colors.mix(face, Themes.night(theme, 0xFF6A6FB0), 0.28f));
        }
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
        if (place == null) {
            place = new Mover(ctx.clock(), t);
            grip = new Mover(ctx.clock(), 0);
        }
        if (held && dragged) {
            place.snap(t);
        } else {
            place.to(t, Motion.HOVER_MS, 0);
        }
        grip.to(held ? 1 : 0, Motion.HOVER_MS, 0);
        paintBlocky(out, theme, b, place.value(), on, hot || held);
        if (place.moving() || grip.moving()) {
            repaint();
        }
        if (showValue) {
            Rect all = bounds();
            String shown = typed == null ? format(value) : typed;
            var m = ctx.measurer();
            float vw = m.width(shown, TextStyle.MEDIUM);
            float ty = Math.round(all.y() + (all.height() - m.lineHeight(TextStyle.MEDIUM)) / 2);
            out.text(shown, Math.round(all.right() - vw), ty, TextStyle.MEDIUM,
                    theme.color(on ? ThemeTokens.TEXT : ThemeTokens.TEXT_DISABLED), TextShadow.NONE);
            if (typed != null) {
                out.fillRect(Math.round(all.right()), ty - 1, 1, m.lineHeight(TextStyle.MEDIUM) + 1, 0,
                        theme.color(ThemeTokens.ACCENT));
            }
        }
    }
}
