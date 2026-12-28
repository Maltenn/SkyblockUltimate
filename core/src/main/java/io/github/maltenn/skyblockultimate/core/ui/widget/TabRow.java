package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntConsumer;

/**
 * The tabs under a sheet's bar (design-language.md 6.3): names without boxes, the open one over a line in
 * the signature gradient that slides from the one before. More tabs than fit: the row moves so that the
 * open one is in the middle of it. A click opens a tab, Left and Right go to the next one.
 */
public final class TabRow extends Component {
    /** Between two names; less where every tab would not fit. */
    private static final float GAP = 14;
    private static final float LEAST_GAP = 6;

    private final String name;
    private final IntConsumer onOpen;
    private List<String> tabs;
    private int open;
    private int hovered = -1;
    private boolean stop = true;
    private Function<Integer, ColorRef> tints = i -> null;
    private UiContext context;
    private TextStyle style = TextStyle.MEDIUM;
    private Mover lineX;
    private Mover lineWidth;

    /**
     * @param name what the tabs choose, for narration
     * @param open the open tab, or -1 for none
     */
    public TabRow(String name, List<String> tabs, int open, IntConsumer onOpen) {
        this.name = Objects.requireNonNull(name);
        this.tabs = List.copyOf(tabs);
        this.open = open;
        this.onOpen = Objects.requireNonNull(onOpen);
    }

    /** The page chooses with its own keys, so the row is no stop of its own. */
    public TabRow noStop() {
        stop = false;
        return this;
    }

    /** A color of its own for a tab at rest, such as a finished one's. Null for the usual one. */
    public TabRow tints(Function<Integer, ColorRef> value) {
        tints = value;
        return this;
    }

    public void tabs(List<String> value) {
        if (!tabs.equals(value)) {
            tabs = List.copyOf(value);
            relayout();
        }
    }

    public List<String> tabs() {
        return tabs;
    }

    /** The open tab, or -1. */
    public int open() {
        return open;
    }

    /** Marks a tab as open without telling anybody; -1 for none. */
    public void show(int index) {
        if (index != open) {
            open = index;
            repaint();
        }
    }

    /** As a click on this tab, also when it is the open one. */
    public void choose(int index) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        if (index != open) {
            sound(UiSound.CLICK);
        }
        show(index);
        onOpen.accept(index);
    }

    private float need(int index) {
        return context == null ? tabs.get(index).length() * 5 : context.measurer().width(tabs.get(index), style);
    }

    private float sum() {
        float sum = 0;
        for (int i = 0; i < tabs.size(); i++) {
            sum += need(i);
        }
        return sum;
    }

    /** Where the name of each tab is, in the whole height of the row. */
    private List<Rect> names() {
        Rect b = bounds();
        // Bold letters are wider in some looks: the light ones where all of the names fit only that way.
        style = TextStyle.MEDIUM;
        float sum = sum();
        if (sum + LEAST_GAP * (tabs.size() - 1) > b.width()) {
            style = TextStyle.BODY;
            sum = sum();
        }
        float gap = tabs.size() < 2 ? 0
                : Math.clamp((float) Math.floor((b.width() - sum) / (tabs.size() - 1)), LEAST_GAP, GAP);
        var all = new ArrayList<Rect>();
        float x = b.x();
        for (int i = 0; i < tabs.size(); i++) {
            float w = need(i);
            all.add(new Rect(x, b.y(), w, b.height()));
            x += w + gap;
        }
        float over = x - gap - b.right();
        if (over > 0) {
            float shift = open < 0 ? 0 : Math.round(Math.clamp(all.get(open).centerX() - b.centerX(), 0, over));
            all.replaceAll(r -> new Rect(r.x() - shift, r.y(), r.width(), r.height()));
        }
        return all;
    }

    /** Where a tab's name is, for a test. */
    public Rect tab(int index) {
        return names().get(index);
    }

    private int at(PointerEvent event) {
        if (!bounds().contains(event.x(), event.y())) {
            return -1;
        }
        var all = names();
        for (int i = 0; i < all.size(); i++) {
            // Half the gap on either side belongs to the name.
            float from = i == 0 ? all.get(i).x() - 4 : (all.get(i - 1).right() + all.get(i).x()) / 2;
            float to = i == all.size() - 1 ? all.get(i).right() + 4 : (all.get(i).right() + all.get(i + 1).x()) / 2;
            if (event.x() >= from && event.x() < to) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public Role role() {
        return Role.BUTTON;
    }

    @Override
    public String label() {
        return name;
    }

    @Override
    public String valueText() {
        return open < 0 || open >= tabs.size() ? "" : tabs.get(open);
    }

    @Override
    public boolean focusable() {
        return stop && !tabs.isEmpty();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(SheetFrame.TABS));
    }

    @Override
    protected void arrange(UiContext ctx) {
        context = ctx;
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        int at = event.button() == PointerEvent.LEFT ? at(event) : -1;
        if (at < 0) {
            return false;
        }
        choose(at);
        return true;
    }

    @Override
    public void onHover(PointerEvent event) {
        int at = at(event);
        if (at != hovered) {
            hovered = at;
            repaint();
        }
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() != Key.LEFT && event.key() != Key.RIGHT) {
            return false;
        }
        int to = open + (event.key() == Key.LEFT ? -1 : 1);
        if (to >= 0 && to < tabs.size()) {
            choose(to);
        }
        return true;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        context = ctx;
        if (!isHovered()) {
            hovered = -1;
        }
        Rect b = bounds();
        var theme = ctx.theme();
        var all = names();
        boolean cut = !all.isEmpty() && (all.getFirst().x() < b.x() || all.getLast().right() > b.right());
        if (cut) {
            out.pushClip(b.x(), b.y(), b.width(), b.height());
        }
        float y = Math.round(b.y() + (b.height() - ctx.measurer().lineHeight(style)) / 2);
        for (int i = 0; i < all.size(); i++) {
            ColorRef own = tints.apply(i);
            out.text(tabs.get(i), all.get(i).x(), y, style, theme.color(own != null ? own
                    : i == open ? ThemeTokens.TEXT : i == hovered ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
        }
        if (open >= 0 && open < all.size()) {
            Rect r = all.get(open);
            if (lineX == null) {
                lineX = new Mover(ctx.clock(), r.x());
                lineWidth = new Mover(ctx.clock(), r.width());
            }
            lineX.to(r.x(), Motion.SWITCH_MS, Motion.SOFT);
            lineWidth.to(r.width(), Motion.SWITCH_MS, 0);
            if (lineX.moving() || lineWidth.moving()) {
                repaint();
            }
            boolean pixel = Surfaces.pixel(theme);
            Surfaces.signatureFill(out, theme, Motion.px(lineX.value(), pixel), b.bottom() - 2,
                    Motion.px(lineWidth.value(), pixel), 2, 0);
        } else {
            lineX = null;
        }
        if (cut) {
            out.popClip();
        }
        if (focusVisible()) {
            Marks.focusRing(out, theme, b.x() - 3, b.y() + 2, b.width() + 6, b.height() - 4, 0);
        }
    }
}
