package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.function.Consumer;

/** An on/off switch with a label. The knob snaps across on a spring ({@link Motion}). */
public final class Toggle extends Component {
    /** An 18 x 10 track (design-language.md 6.2); square since round 8, a pill only in a theme that rounds. */
    static final float TRACK_W = 18;
    static final float TRACK_H = 10;
    static final float KNOB = 6;
    static final float KNOB_INSET = 2;
    /** One half of a list row's switch, which spells out On and Off (round 10). */
    static final float HALF_W = 22;
    static final float HALF_H = 14;

    private final String text;
    private final Consumer<Boolean> onChange;
    private final boolean bare;
    private boolean on;
    private Mover knob;

    public Toggle(String text, boolean initial, Consumer<Boolean> onChange) {
        this(text, initial, onChange, false);
    }

    /**
     * {@code bare}: the switch only, for a list row that draws the label itself: two halves
     * saying On and Off, the current one raised and lit (round 10, Marc and Lucas's pick).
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
            return new Size(c.clampWidth(2 * HALF_W + 2), c.clampHeight(16));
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
        sound(on ? UiSound.SWITCH_ON : UiSound.SWITCH_OFF);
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
        return isHovered();
    }

    /**
     * On and Off side by side in one well. The raised face slides from one to the other: accent
     * while on, grey while off, so the state reads from the word, the side and the colour.
     */
    private void paintHalves(DrawList out, UiContext ctx, Theme theme, float x, float y) {
        boolean pixel = Surfaces.pixel(theme);
        float w = 2 * HALF_W + 2;
        out.strokeRect(x - 1, y - 1, w + 2, HALF_H + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(x, y, w, HALF_H, 0, theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        float share = Math.clamp(knob.value(), 0f, 1f);
        float fx = x + Motion.px((1 - share) * (HALF_W + 2), pixel);
        int grey = theme.color(ThemeTokens.SURFACE_SELECTED) | 0xFF000000;
        int face = Colors.mix(grey, theme.color(ThemeTokens.ACCENT), enabled() ? share : 0);
        if (hot() && enabled()) {
            face = Colors.mix(face, 0xFFFFFFFF, 0.08f);
        }
        if (pixel) {
            out.fillRect(fx, y, HALF_W, HALF_H, 0, face);
        } else {
            out.fillGradient(fx, y, HALF_W, HALF_H, 0, Colors.mix(face, 0xFFFFFFFF, 0.14f), face, 0.5f,
                    Colors.mix(face, 0xFF000000, 0.14f));
        }
        Surfaces.bevel(out, theme, fx, y, HALF_W, HALF_H, false);
        word(out, ctx, theme, "ON", x, y, share > 0.5f);
        word(out, ctx, theme, "OFF", x + HALF_W + 2, y, share <= 0.5f);
        if (focusVisible()) {
            Marks.focusRing(out, theme, x - 1, y - 1, w + 2, HALF_H + 2, 0);
        }
    }

    private void word(DrawList out, UiContext ctx, Theme theme, String word, float x, float y, boolean lit) {
        int color = theme.color(!enabled() ? ThemeTokens.TEXT_DISABLED
                : !lit ? ThemeTokens.TEXT_MUTED : on ? ThemeTokens.TEXT_ON_ACCENT : ThemeTokens.TEXT);
        float tw = ctx.measurer().width(word, TextStyle.CAPTION);
        out.text(word, Math.round(x + (HALF_W - tw) / 2), Math.round(y + (HALF_H - 8) / 2), TextStyle.CAPTION, color,
                TextShadow.NONE);
    }

    /** Whether the knob is still moving, so the screen keeps repainting until it stops. */
    public boolean animating() {
        return knob != null && knob.moving();
    }

    /**
     * The blocky switch (Lite since round 6, every look since round 8): a pressed-in well, the
     * accent in it when on, and a square bevelled knob that snaps across, a little past its end
     * and back, stretching while it moves. Overhaul lights the well and the knob from above and
     * moves in fractions of a pixel; the pixel looks stay flat and step in whole ones.
     */
    private void paintBlocky(DrawList out, Theme theme, float x, float y, ColorRef track, ColorRef knobColor) {
        boolean lit = on && enabled();
        boolean pixel = Surfaces.pixel(theme);
        int flat = theme.color(track);
        if (pixel || !lit) {
            out.fillRect(x, y, TRACK_W, TRACK_H, 0, flat);
        } else {
            out.fillGradient(x, y, TRACK_W, TRACK_H, 0, theme.color(ThemeTokens.ACCENT_BOTTOM), flat, 0.5f,
                    theme.color(ThemeTokens.ACCENT_TOP));
        }
        if (!pixel) {
            Surfaces.innerShadow(out, theme, x, y, TRACK_W, 0);
        }
        Surfaces.bevel(out, theme, x, y, TRACK_W, TRACK_H, true);
        float size = TRACK_H - 2;
        float stretch = Motion.px(Math.min(2, Math.abs(knob.velocity()) * 160), pixel);
        float kx = x + 1 + Motion.px(knob.value() * (TRACK_W - size - 2), pixel);
        if (knob.target() > 0.5f) {
            kx -= stretch; // the tail trails behind
        }
        kx = Math.max(x, kx);
        float kw = Math.min(size + stretch, x + TRACK_W + 1 - kx);
        int face = lit ? pixel ? 0xFFE9E8FF : theme.color(ThemeTokens.KNOB_ON) : theme.color(knobColor);
        out.strokeRect(kx - 1, y, kw + 2, size + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        if (pixel) {
            out.fillRect(kx, y + 1, kw, size, 0, face);
        } else {
            out.fillGradient(kx, y + 1, kw, size, 0, face, Colors.mix(face, 0xFF000000, 0.06f), 0.5f,
                    Colors.mix(face, Themes.night(theme, 0xFF6A6FB0), 0.28f));
        }
        Surfaces.bevel(out, theme, kx, y + 1, kw, size, false);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        if (knob == null) {
            knob = new Mover(ctx.clock(), on ? 1 : 0);
        }
        knob.to(on ? 1 : 0, Motion.SWITCH_MS, Motion.SNAP);
        Rect b = bounds();
        var theme = ctx.theme();
        float ty = b.y() + (b.height() - TRACK_H) / 2;
        // design-language.md 6.2: off is a quiet track with a muted knob, on is the accent track
        // with the light knob; disabled sinks the track.
        ColorRef track = !enabled() ? ThemeTokens.SURFACE_SUNKEN : on ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED;
        ColorRef knobColor = !enabled() ? ThemeTokens.TEXT_DISABLED
                : on ? ThemeTokens.KNOB_ON : hot() ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED;
        float radius = Math.min(TRACK_H / 2, theme.number(ThemeTokens.RADIUS_TOGGLE, TRACK_H / 2));
        boolean blocky = Surfaces.blocky(theme);
        if (bare && blocky) {
            paintHalves(out, ctx, theme, b.x(), Math.round(b.y() + (b.height() - HALF_H) / 2));
            if (animating()) {
                repaint();
            }
            return;
        }
        if (blocky) {
            paintBlocky(out, theme, b.x(), Math.round(ty), track, knobColor);
        } else if (on && enabled()) {
            Surfaces.fill(out, theme, Surfaces.Kind.ACCENT, b.x(), ty, TRACK_W, TRACK_H, radius, theme.color(track));
        } else {
            out.fillRect(b.x(), ty, TRACK_W, TRACK_H, radius, theme.color(track));
            Surfaces.innerShadow(out, theme, b.x(), ty, TRACK_W, radius);
        }
        if (!blocky) {
            float k = knob.value();
            float kx = b.x() + KNOB_INSET + k * (TRACK_W - KNOB - 2 * KNOB_INSET);
            float ky = ty + KNOB_INSET;
            if (on && enabled()) {
                out.shadow(kx, ky, KNOB, KNOB, KNOB / 2, 1, 1, theme.color(ThemeTokens.SHADOW) & 0x00FFFFFF | 0x4D000000);
            }
            out.fillRect(kx, ky, KNOB, KNOB, KNOB / 2, theme.color(knobColor));
        }
        if (focusVisible()) {
            Marks.focusRing(out, theme, b.x(), ty, TRACK_W, TRACK_H, radius);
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
