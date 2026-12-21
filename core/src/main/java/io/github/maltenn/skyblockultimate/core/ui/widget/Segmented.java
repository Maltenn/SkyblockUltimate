package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One of up to four options side by side (design-language.md 6.2, segmented choice): a sunken
 * strip of {@code segmented_width} with equal segments, the chosen one a lit {@code
 * surface_selected} pill inset 2 with its label in Medium. A click on a segment chooses it; Left
 * and Right move, Enter and Space go to the next option.
 */
public final class Segmented extends Component {
    static final float PILL_INSET = 2;

    private final String text;
    private final List<String> options;
    private final Function<String, String> names;
    private final Consumer<String> onChange;
    private int index;
    private int hoverIndex = -1;
    private Mover pill;

    /**
     * @param text the setting's name, for narration (the row draws it)
     * @param names the shown name of each option value
     */
    public Segmented(String text, List<String> options, Function<String, String> names, String initial,
            Consumer<String> onChange) {
        this.text = Objects.requireNonNull(text);
        this.options = List.copyOf(options);
        if (this.options.isEmpty()) {
            throw new IllegalArgumentException("a choice needs options");
        }
        this.names = Objects.requireNonNull(names);
        this.onChange = Objects.requireNonNull(onChange);
        this.index = Math.max(0, this.options.indexOf(initial));
    }

    public String value() {
        return options.get(index);
    }

    public List<String> options() {
        return options;
    }

    /** Chooses an option by index and reports it if it changed. */
    public void choose(int value) {
        int clamped = Math.floorMod(value, options.size());
        if (clamped != index) {
            index = clamped;
            sound(UiSound.CLICK);
            onChange.accept(value());
        }
        repaint();
    }

    /** Goes to the next option, wrapping (a click on the row outside the strip). */
    public void next() {
        choose(index + 1);
    }

    /** The bounds of one segment. */
    public Rect segment(int i) {
        Rect b = bounds();
        float w = b.width() / options.size();
        return new Rect(b.x() + i * w, b.y(), w, b.height());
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
        return names.apply(value());
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        // The token width, or wider only when a label would not fit its segment (the game font's bold
        // labels are wider tha Oxanium's), so the strips in a column keep one edge in the usual case.
        float widest = 0;
        for (String option : options) {
            widest = Math.max(widest, ctx.measurer().width(names.apply(option), TextStyle.MEDIUM));
        }
        float width = Math.max(ctx.theme().number(ThemeTokens.SEGMENTED_WIDTH, 116),
                options.size() * (float) Math.ceil(widest + 2 * PILL_INSET + 2));
        return new Size(c.clampWidth(width), c.clampHeight(16));
    }

    private int indexAt(float x) {
        Rect b = bounds();
        int i = (int) Math.floor((x - b.x()) / (b.width() / options.size()));
        return Math.max(0, Math.min(options.size() - 1, i));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (!enabled() || event.button() != PointerEvent.LEFT) {
            return false;
        }
        choose(indexAt(event.x()));
        return true;
    }

    /** Tracks which segment is under the pointer for its hover colour. */
    @Override
    public void onHover(PointerEvent event) {
        int at = bounds().contains(event.x(), event.y()) ? indexAt(event.x()) : -1;
        if (at != hoverIndex) {
            hoverIndex = at;
            repaint();
        }
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (!enabled()) {
            return false;
        }
        if (event.key() == Key.RIGHT || event.key() == Key.ENTER || event.key() == Key.SPACE) {
            choose(index + 1);
            return true;
        }
        if (event.key() == Key.LEFT) {
            choose(index - 1);
            return true;
        }
        return false;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        var m = ctx.measurer();
        float radius = theme.number(ThemeTokens.RADIUS, 3);
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, b.x(), b.y(), b.width(), b.height(), radius,
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        if (!isHovered()) {
            hoverIndex = -1;
        }
        boolean blocky = Surfaces.blocky(theme);
        boolean pixel = Surfaces.pixel(theme);
        if (pill == null) {
            pill = new Mover(ctx.clock(), index);
        }
        pill.to(index, Motion.SWITCH_MS, options.size() > 1 ? Motion.SNAP / 2 : 0);
        float inset = blocky ? 1 : PILL_INSET;
        float segment = b.width() / options.size();
        // The chosen block slides to its place, and never past the strip's own ends.
        float px = b.x() + inset + Motion.px(Math.max(0, Math.min(options.size() - 1, pill.value())) * segment, pixel);
        float py = b.y() + inset;
        float pw = segment - 2 * inset;
        float ph = b.height() - 2 * inset;
        float pr = Math.max(0, radius - 1);
        if (blocky) {
            out.strokeRect(px - 1, py - 1, pw + 2, ph + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        } else {
            out.shadow(px, py, pw, ph, pr, 1, 1, theme.color(ThemeTokens.SHADOW) & 0x00FFFFFF | 0x40000000);
        }
        Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, px, py, pw, ph, pr,
                theme.color(enabled() ? ThemeTokens.SURFACE_SELECTED : ThemeTokens.SURFACE_RAISED));
        if (pill.moving()) {
            repaint();
        }
        for (int i = 0; i < options.size(); i++) {
            Rect s = segment(i);
            boolean chosen = i == index;
            String name = names.apply(options.get(i));
            TextStyle style = chosen ? TextStyle.MEDIUM : TextStyle.BODY;
            var color = !enabled() ? ThemeTokens.TEXT_DISABLED
                    : chosen ? ThemeTokens.TEXT : i == hoverIndex ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED;
            float tw = m.width(name, style);
            float tx = Math.round(s.x() + (s.width() - tw) / 2);
            float ty = Math.round(s.y() + (s.height() - m.lineHeight(style)) / 2);
            out.text(name, tx, ty, style, theme.color(color), TextShadow.NONE);
        }
        if (focusVisible()) {
            Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), radius);
        }
    }
}
