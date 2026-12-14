package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * A virtualised list of rows with one fixed height: only rows inside the viewport exist as
 * components, so a settings list with thousands of entries costs the same as one with twenty.
 * Rows are created on demand by index and dropped when they scroll far out of view.
 */
public final class ScrollList extends Component {
    private final IntFunction<Component> rowFactory;
    private final float rowHeight;
    private final Map<Integer, Component> live = new HashMap<>();
    private final List<Component> visible = new ArrayList<>();
    private int count;
    private float scroll;
    private UiContext context;

    public ScrollList(int count, float rowHeight, IntFunction<Component> rowFactory) {
        if (!(rowHeight > 0)) {
            throw new IllegalArgumentException("row height must be positive");
        }
        this.count = count;
        this.rowHeight = rowHeight;
        this.rowFactory = rowFactory;
    }

    /** Changes the number of rows, for example after a search; rows are created again. */
    public void setCount(int value) {
        count = value;
        live.clear();
        scroll = clampScroll(scroll);
        relayout();
    }

    public int count() {
        return count;
    }

    public float scroll() {
        return scroll;
    }

    public float contentHeight() {
        return count * rowHeight;
    }

    public void scrollTo(float value) {
        float clamped = clampScroll(value);
        if (clamped != scroll) {
            scroll = clamped;
            if (context != null) {
                arrange(context);
            }
            repaint();
        }
    }

    /** Scrolls the least amount that shows the row. */
    public void reveal(int index) {
        float top = index * rowHeight;
        if (top < scroll) {
            scrollTo(top);
        } else if (top + rowHeight > scroll + bounds().height()) {
            scrollTo(top + rowHeight - bounds().height());
        }
    }

    private float clampScroll(float value) {
        return Math.max(0, Math.min(value, Math.max(0, contentHeight() - bounds().height())));
    }

    /** Index of the first row at least partly in view. */
    public int firstVisible() {
        return Math.min(count, (int) Math.floor(scroll / rowHeight));
    }

    /** Index after the last row at least partly in view. */
    public int endVisible() {
        return Math.min(count, (int) Math.ceil((scroll + bounds().height()) / rowHeight));
    }

    /** How many row components exist right now; stays near the number of visible rows. */
    public int liveRows() {
        return live.size();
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
        scroll = clampScroll(scroll);
        Rect b = bounds();
        int first = firstVisible();
        int end = endVisible();
        live.keySet().removeIf(i -> i < first - 4 || i >= end + 4);
        visible.clear();
        for (int i = first; i < end; i++) {
            Component row = live.computeIfAbsent(i, index -> adopt(rowFactory.apply(index)));
            row.setBounds(new Rect(b.x(), b.y() + i * rowHeight - scroll, b.width(), rowHeight), ctx);
            visible.add(row);
        }
    }

    @Override
    public boolean onScroll(float x, float y, float amount) {
        float before = scroll;
        scrollTo(scroll - amount * rowHeight);
        return scroll != before;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case PAGE_UP -> scrollTo(scroll - bounds().height());
            case PAGE_DOWN -> scrollTo(scroll + bounds().height());
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        out.pushClip(b.x(), b.y(), b.width(), b.height());
        for (Component row : visible) {
            row.paint(out, ctx);
        }
        out.popClip();
        float content = contentHeight();
        if (content > b.height()) {
            float thumbH = Math.max(8, b.height() * b.height() / content);
            float thumbY = b.y() + (b.height() - thumbH) * scroll / (content - b.height());
            out.fillRect(b.right() - 2, thumbY, 2, thumbH, 1, ctx.theme().color(ThemeTokens.TEXT_MUTED));
        }
    }
}
