package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.anim.Glide;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;

/**
 * A virtualised list of rows: only rows inside the viewport exist as components, so a settings
 * list with thousands of entries costs the same as one with twenty. Rows are created on demand by
 * index and dropped when they scroll far out of view. Rows share one height, or each index has its
 * own (section labels are taller than rows).
 *
 * <p>The scrollbar follows design-language.md 6.2: a 2 gp thumb, no track, hidden at rest; it
 * shows while the pointer is over the list or for 600 ms after a scroll, widens to 4 gp under the
 * pointer, and its strip (8 gp over the content edge, or the {@link #gutter}) can be dragged (the
 * drag stays captured).
 */
public final class ScrollList extends Component {
    static final float THUMB = 2;
    static final float THUMB_HOVER = 4;
    static final float STRIP = 8;
    static final float MIN_THUMB = 16;
    static final double SHOW_AFTER_SCROLL_MS = 600;
    static final double FADE_MS = 80;
    /** How far the bottom fade reaches into the rows, in gp. */
    static final float FADE_EDGE = 14;

    private final IntFunction<Component> rowFactory;
    private final IntToDoubleFunction heights;
    private final float unit;
    private final Map<Integer, Component> live = new HashMap<>();
    private final List<Component> visible = new ArrayList<>();
    private float[] offsets = new float[1];
    private int count;
    private float scroll;
    private UiContext context;
    private double lastScrollAt = Double.NEGATIVE_INFINITY;
    /** What the picture still has to travel after a turn of the wheel; the rows themselves are at rest. */
    private final Glide glide = new Glide();
    private boolean dragging;
    private float dragFrom;
    private float dragScroll;
    private float gutter;
    private ColorRef fadeTo;

    /** Rows of one height. */
    public ScrollList(int count, float rowHeight, IntFunction<Component> rowFactory) {
        this(count, rowHeight, i -> rowHeight, rowFactory);
    }

    /**
     * Rows of their own heights; {@code unit} is one wheel step (a plain row with its gap).
     */
    public ScrollList(int count, float unit, IntToDoubleFunction heights, IntFunction<Component> rowFactory) {
        if (!(unit > 0)) {
            throw new IllegalArgumentException("unit must be positive");
        }
        this.unit = unit;
        this.heights = heights;
        this.rowFactory = rowFactory;
        setCountQuietly(count);
    }

    private void setCountQuietly(int value) {
        count = value;
        offsets = new float[count + 1];
        for (int i = 0; i < count; i++) {
            offsets[i + 1] = offsets[i] + (float) Math.max(0, heights.applyAsDouble(i));
        }
    }

    /**
     * Keeps a strip of this width at the right free of rows, for the scrollbar, so a control at a
     * row's right edge never sits under the scrollbar's strip. Zero (the default) puts the strip
     * over the rows' edge.
     */
    public ScrollList gutter(float width) {
        gutter = Math.max(0, width);
        relayout();
        return this;
    }

    /**
     * Fades the rows out over the last {@link #FADE_EDGE} gp into the given colour while more rows
     * wait below, so a list cut by its frame reads as one that goes on (round 7).
     */
    public ScrollList fadeBottom(ColorRef color) {
        fadeTo = color;
        return this;
    }

    private float rowWidth() {
        return Math.max(0, bounds().width() - gutter);
    }

    private float strip() {
        return gutter > 0 ? gutter : STRIP;
    }

    /** Changes the number of rows, for example after a search; rows are created again. */
    public void setCount(int value) {
        setCountQuietly(value);
        live.clear();
        visible.clear();
        scroll = clampScroll(scroll);
        if (context != null) {
            arrange(context);
        }
        relayout();
    }

    /**
     * Reads every row's height again without dropping the row components, for rows that grow or
     * shrink over a few frames (an expanding group); the focus and hover stay where they are.
     */
    public void refreshHeights() {
        offsets = new float[count + 1];
        for (int i = 0; i < count; i++) {
            offsets[i + 1] = offsets[i] + (float) Math.max(0, heights.applyAsDouble(i));
        }
        scroll = clampScroll(scroll);
        if (context != null) {
            arrange(context);
        }
        repaint();
    }

    public int count() {
        return count;
    }

    public float scroll() {
        return scroll;
    }

    public float contentHeight() {
        return offsets[count];
    }

    /** Top of a row in the content, before scrolling. */
    public float top(int index) {
        return offsets[Math.max(0, Math.min(count, index))];
    }

    public float height(int index) {
        return offsets[index + 1] - offsets[index];
    }

    public void scrollTo(float value) {
        float clamped = clampScroll(value);
        glide.stop();
        if (clamped != scroll) {
            scroll = clamped;
            if (context != null) {
                arrange(context);
                lastScrollAt = context.clock().now();
            }
            repaint();
        }
    }

    /** Scrolls the least amount that shows the row. */
    public void reveal(int index) {
        if (bounds().height() <= 0) {
            // What is in view is not known yet: it is shown once the list has a size.
            waiting = index;
            return;
        }
        float top = top(index);
        float bottom = top(index + 1);
        if (top < scroll) {
            scrollTo(top);
        } else if (bottom > scroll + bounds().height()) {
            scrollTo(bottom - bounds().height());
        }
    }

    /** A row to bring into view as soon as the list has a size, or -1. */
    private int waiting = -1;

    private float clampScroll(float value) {
        return Math.max(0, Math.min(value, Math.max(0, contentHeight() - bounds().height())));
    }

    /** Index of the row at a content position. */
    private int indexAt(float contentY) {
        int at = Arrays.binarySearch(offsets, 0, count + 1, contentY);
        int index = at >= 0 ? at : -at - 2;
        return Math.max(0, Math.min(count, index));
    }

    /** Index of the first row at least partly in view. */
    public int firstVisible() {
        if (count == 0) {
            return 0;
        }
        int i = indexAt(scroll);
        while (i < count && top(i + 1) <= scroll) {
            i++;
        }
        return Math.min(count, i);
    }

    /** Index after the last row at least partly in view. */
    public int endVisible() {
        float bottom = scroll + bounds().height();
        int i = firstVisible();
        while (i < count && top(i) < bottom) {
            i++;
        }
        return i;
    }

    /** How many row components exist right now; stays near the number of visible rows. */
    public int liveRows() {
        return live.size();
    }

    /**
     * The component of a row, created if needed and placed where it would be (it may be outside
     * the viewport until {@link #reveal} scrolls to it).
     */
    public Component row(int index) {
        if (index < 0 || index >= count) {
            return null;
        }
        Component row = live.computeIfAbsent(index, i -> adopt(rowFactory.apply(i)));
        if (context != null) {
            Rect b = bounds();
            row.setBounds(new Rect(b.x(), b.y() + top(index) - scroll, rowWidth(), height(index)), context);
        }
        return row;
    }

    /** The index of a live row component, or -1. */
    public int indexOf(Component row) {
        for (Map.Entry<Integer, Component> e : live.entrySet()) {
            if (e.getValue() == row) {
                return e.getKey();
            }
        }
        return -1;
    }

    @Override
    public Role role() {
        return Role.LIST;
    }

    @Override
    public List<Component> children() {
        return visible;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(200), c.clampHeight(Math.min(contentHeight(), 200)));
    }

    @Override
    protected void arrange(UiContext ctx) {
        context = ctx;
        if (waiting >= 0 && bounds().height() > 0) {
            int index = waiting;
            waiting = -1;
            scroll = Math.max(Math.min(scroll, top(index)), top(index + 1) - bounds().height());
        }
        scroll = clampScroll(scroll);
        Rect b = bounds();
        int first = firstVisible();
        int end = endVisible();
        live.keySet().removeIf(i -> i < first - 4 || i >= end + 4);
        visible.clear();
        for (int i = first; i < end; i++) {
            Component row = live.computeIfAbsent(i, index -> adopt(rowFactory.apply(index)));
            row.setBounds(new Rect(b.x(), b.y() + top(i) - scroll, rowWidth(), height(i)), ctx);
            visible.add(row);
        }
    }

    @Override
    public boolean onScroll(float x, float y, float amount) {
        return glideTo(scroll - amount * unit);
    }

    /** {@link #scrollTo} for the player's own scrolling: the rows are there at once, their picture follows. */
    private boolean glideTo(float value) {
        float before = scroll;
        float left = context == null ? 0 : glide.left(context.clock());
        scrollTo(value);
        if (context != null) {
            glide.moved(left + before - scroll, bounds().height());
        }
        return scroll != before;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case PAGE_UP -> glideTo(scroll - bounds().height());
            case PAGE_DOWN -> glideTo(scroll + bounds().height());
            default -> {
                return false;
            }
        }
        return true;
    }

    // ---- scrollbar ------------------------------------------------------------------------------

    private boolean overflows() {
        return contentHeight() > bounds().height() + 0.5f;
    }

    private float thumbLength() {
        Rect b = bounds();
        return Math.min(b.height(), Math.max(MIN_THUMB, b.height() * b.height() / contentHeight()));
    }

    private float thumbY() {
        Rect b = bounds();
        float range = contentHeight() - b.height();
        return b.y() + (range <= 0 ? 0 : (b.height() - thumbLength()) * scroll / range);
    }

    /** Whether the thumb shows now (pointer over the list, a drag, or a recent scroll). */
    public boolean scrollbarShown() {
        if (!overflows()) {
            return false;
        }
        return dragging || hoverWithin() || context != null && context.clock().now() - lastScrollAt < SHOW_AFTER_SCROLL_MS;
    }

    @Override
    protected boolean claimsPoint(float x, float y) {
        return scrollbarShown() && x >= bounds().right() - strip();
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (event.button() != PointerEvent.LEFT || !overflows() || event.x() < bounds().right() - strip()) {
            return false;
        }
        float y = thumbY();
        float len = thumbLength();
        if (event.y() < y || event.y() >= y + len) {
            // A click on the strip beside the thumb jumps there, centred on the pointer.
            float range = contentHeight() - bounds().height();
            float t = (event.y() - bounds().y() - len / 2) / Math.max(1, bounds().height() - len);
            scrollTo(t * range);
        }
        dragging = true;
        dragFrom = event.y();
        dragScroll = scroll;
        repaint();
        return true;
    }

    @Override
    public void onPointerDrag(PointerEvent event) {
        if (!dragging) {
            return;
        }
        float range = contentHeight() - bounds().height();
        float track = Math.max(1, bounds().height() - thumbLength());
        scrollTo(dragScroll + (event.y() - dragFrom) * range / track);
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        dragging = false;
        repaint();
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        context = ctx;
        Rect b = bounds();
        // A pixel or two wider than the rows: a blocky row's outline lies just outside it.
        out.pushClip(b.x() - 2, b.y(), b.width() + 2 + (gutter > 0 ? 0 : 2), b.height());
        float left = glide.left(ctx.clock());
        if (left == 0) {
            for (Component row : visible) {
                row.paint(out, ctx);
            }
        } else {
            repaint();
            out.pushTransform(0, -Motion.px(left, Surfaces.pixel(ctx.theme())), 1);
            float from = clampScroll(scroll + left);
            for (int i = indexAt(from); i < count && top(i) < from + b.height(); i++) {
                Component row = row(i); // some have just left the rows that can be clicked
                if (row.bounds().height() > 0) {
                    row.paint(out, ctx);
                }
            }
            out.popTransform();
        }
        out.popClip();
        if (fadeTo != null && overflows() && scroll < contentHeight() - b.height() - 0.5f) {
            int to = ctx.theme().color(fadeTo);
            float rows = b.width() - gutter + 4;
            float h = Math.min(FADE_EDGE, b.height() / 3);
            out.fillGradient(b.x() - 2, b.bottom() - h, rows, h, 0, to & 0x00FFFFFF, Colors.withAlpha(to, 150), 0.6f, to);
        }
        if (!overflows()) {
            return;
        }
        double sinceScroll = ctx.clock().now() - lastScrollAt;
        boolean pointer = hoverWithin() || dragging;
        float alpha;
        if (pointer) {
            alpha = 1;
        } else if (sinceScroll < SHOW_AFTER_SCROLL_MS) {
            alpha = 1;
            repaint(); // keep painting until the fade is over
        } else if (sinceScroll < SHOW_AFTER_SCROLL_MS + FADE_MS && !ctx.clock().reducedMotion()) {
            alpha = (float) (1 - (sinceScroll - SHOW_AFTER_SCROLL_MS) / FADE_MS);
            repaint();
        } else {
            return;
        }
        Component hover = uiRoot() == null ? null : uiRoot().hovered();
        boolean onThumb = dragging || hover == this;
        float w = onThumb ? THUMB_HOVER : THUMB;
        int muted = ctx.theme().color(onThumb ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED);
        float base = dragging ? 1f : onThumb ? 0.7f : 0.4f;
        int color = Colors.withAlpha(muted, Math.round(255 * base * alpha));
        float x = gutter > 0 ? b.right() - gutter / 2 - w / 2 : b.right() - w - 1;
        out.fillRect(x, thumbY(), w, thumbLength(), Surfaces.round(ctx.theme(), w / 2), color);
    }
}
