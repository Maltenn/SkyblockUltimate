package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Tween;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.function.Consumer;

/** An on/off switch with a label. The knob slides with a time-based animation. */
public final class Toggle extends Component {
    /** An 18 x 10 pill track with a round 6 px knob inset 2 (design-language.md 6.2). */
    static final float TRACK_W = 18;
    static final float TRACK_H = 10;
    static final float KNOB = 6;
    static final float KNOB_INSET = 2;

    private final String text;
    private final Consumer<Boolean> onChange;
    private final boolean bare;
    private boolean on;
    private Tween knob;

    public Toggle(String text, boolean initial, Consumer<Boolean> onChange) {
        this(text, initial, onChange, false);
    }

    /**
     * {@code bare}: the track only, for a list row that draws the label itself; the knob then
     * lights up while the pointer is anywhere on the row (6.2).
     */
    public Toggle(String text, boolean initial, Consumer<Boolean> onChange, boolean bare) {
        this.text = text;
        this.on = initial;
        this.onChange = onChange;
        this.bare = bare;
    }

    public boolean isOn() {
        return on;
    }

    /** Sets the state without notifying, for example when the setting changed elsewhere. */
    public void setOn(boolean value) {
        on = value;
        repaint();
    }

    @Override
    public Role role() {
        return Role.TOGGLE;
    }

    @Override
    public String label() {
        return text;
    }

    @Override
    public String valueText() {
        return on ? "on" : "off";
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        if (bare) {
            return new Size(c.clampWidth(TRACK_W), c.clampHeight(16));
        }
        float w = TRACK_W + 4 + ctx.measurer().width(text, false);
        return new Size(c.clampWidth(w), c.clampHeight(Math.max(TRACK_H, ctx.measurer().lineHeight())));
    }

    /** Flips the switch and reports it (a click on its row). */
    public void flip() {
        if (enabled()) {
            flipNow();
        }
    }

    private void flipNow() {
        on = !on;
        onChange.accept(on);
        repaint();
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (!enabled() || event.button() != PointerEvent.LEFT) {
            return false;
        }
        flipNow();
        return true;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (enabled() && (event.key() == Key.ENTER || event.key() == Key.SPACE)) {
            flipNow();
            return true;
        }
        return false;
    }

    private boolean hot() {
        return bare && parent() != null ? parent().hoverWithin() : isHovered();
    }

    /** Whether the knob is still moving, so the screen keeps repainting until it stops. */
    public boolean animating() {
        return knob != null && !knob.isDone();
    }

    /**
     * The pixel switch (Lite, round 6): a pressed-in well, accent when on, and a square bevelled
     * knob that steps a whole pixel at a time, like a vanilla button.
     */
    private void paintPixel(DrawList out, io.github.maltenn.skyblockultimate.core.ui.Theme theme, float x, float y,
                            ColorRef track, ColorRef knobColor) {
        boolean lit = on && enabled();
        out.fillRect(x, y, TRACK_W, TRACK_H, 0, theme.color(track));
        Surfaces.bevel(out, theme, x, y, TRACK_W, TRACK_H, true);
        float size = TRACK_H - 2;
        float kx = Math.round(x + 1 + knob.value() * (TRACK_W - size - 2));
        int face = lit ? 0xFFE9E8FF : theme.color(knobColor);
        out.fillRect(kx, y + 1, size, size, 0, face);
        Surfaces.bevel(out, theme, kx, y + 1, size, size, false);
        out.strokeRect(kx - 1, y, size + 2, size + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        if (knob == null) {
            knob = new Tween(ctx.clock(), on ? 1 : 0);
        }
        knob.animateTo(on ? 1 : 0, ctx.durationMs(), Easing.EASE_OUT);
        Rect b = bounds();
        var theme = ctx.theme();
        float ty = b.y() + (b.height() - TRACK_H) / 2;
        // design-language.md 6.2: off is a quiet track with a muted knob, on is the accent track
        // with the light knob; disabled sinks the track.
        ColorRef track = !enabled() ? ThemeTokens.SURFACE_SUNKEN : on ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED;
        ColorRef knobColor = !enabled() ? ThemeTokens.TEXT_DISABLED
                : on ? ThemeTokens.KNOB_ON : hot() ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED;
        float radius = Math.min(TRACK_H / 2, theme.number(ThemeTokens.RADIUS_TOGGLE, TRACK_H / 2));
        if (Surfaces.pixel(theme)) {
            paintPixel(out, theme, b.x(), Math.round(ty), track, knobColor);
        } else if (on && enabled()) {
            Surfaces.fill(out, theme, Surfaces.Kind.ACCENT, b.x(), ty, TRACK_W, TRACK_H, radius, theme.color(track));
        } else {
            out.fillRect(b.x(), ty, TRACK_W, TRACK_H, radius, theme.color(track));
            Surfaces.innerShadow(out, theme, b.x(), ty, TRACK_W, radius);
        }
        if (!Surfaces.pixel(theme)) {
            float k = knob.value();
            float kx = b.x() + KNOB_INSET + k * (TRACK_W - KNOB - 2 * KNOB_INSET);
            float ky = ty + KNOB_INSET;
            if (on && enabled()) {
                out.shadow(kx, ky, KNOB, KNOB, KNOB / 2, 1, 1, theme.color(ThemeTokens.SHADOW) & 0x00FFFFFF | 0x4D000000);
            }
            out.fillRect(kx, ky, KNOB, KNOB, KNOB / 2, theme.color(knobColor));
        }
        if (focusVisible()) {
            out.strokeRect(b.x() - 1, ty - 1, TRACK_W + 2, TRACK_H + 2, 1, radius + 1, theme.color(ThemeTokens.FOCUS_GAP));
            out.strokeRect(b.x() - 2, ty - 2, TRACK_W + 4, TRACK_H + 4, 1, radius + 2, theme.color(ThemeTokens.FOCUS_RING));
        }
        if (bare) {
            if (animating()) {
                repaint();
            }
            return;
        }
        out.text(text, b.x() + TRACK_W + 4, b.y() + (b.height() - ctx.measurer().lineHeight()) / 2, 1,
                theme.color(enabled() ? ThemeTokens.TEXT : ThemeTokens.TEXT_DISABLED), false, TextShadow.NONE);
        if (animating()) {
            repaint();
        }
    }
}
