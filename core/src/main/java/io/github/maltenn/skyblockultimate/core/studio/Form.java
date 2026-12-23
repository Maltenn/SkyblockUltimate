package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.List;

/** Named rows of controls that scroll together. The control in use is always in view. */
final class Form extends Component {
    static final float STEP = 20, CONTROL = 16, GAP = 4, GUTTER = 8;

    /** @param width 0 shares what is left, below 0 is the control's own width */
    record Cell(Component control, float width) {
    }

    /** @param label blank for a row that goes on with the one before */
    record Row(String label, List<Cell> cells) {
    }

    private List<Row> rows = List.of();
    private float scroll;
    /** A shared cell is not narrower than this while a wide one beside it can give. */
    private static final float LEAST = 60;
    private float labels;
    private Component shownFocus;
    private boolean dragging;

    void set(List<Row> value) {
        rows = List.copyOf(value);
        rows.forEach(row -> row.cells().forEach(cell -> adopt(cell.control())));
        relayout();
    }

    /** A window can be smaller than the page needs; a size below nothing is not one. */
    static Rect rect(float x, float y, float width, float height) {
        return new Rect(x, y, Math.max(0, width), Math.max(0, height));
    }

    void toTop() {
        scroll = 0;
        shownFocus = null;
    }

    /** The name of the row this control stands in, or empty. */
    String row(Component control) {
        String label = "";
        for (Row row : rows) {
            if (!row.label().isEmpty()) label = row.label();
            for (Cell cell : row.cells()) if (cell.control() == control) return label;
        }
        return "";
    }

    @Override
    public Role role() {
        return Role.LIST;
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>();
        rows.forEach(row -> row.cells().forEach(cell -> all.add(cell.control())));
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(200), c.clampHeight(rows.size() * STEP));
    }

    private float most() {
        return Math.max(0, rows.size() * STEP - bounds().height());
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        scroll = Math.clamp(scroll, 0, most());
        labels = 0;
        for (Row row : rows) labels = Math.max(labels, ctx.measurer().width(row.label(), TextStyle.BODY) + 8);
        float left = b.x() + labels, right = b.right() - GUTTER;
        for (int i = 0; i < rows.size(); i++) {
            var cells = rows.get(i).cells();
            float free = right - left - GAP * Math.max(0, cells.size() - 1);
            int shares = 0;
            var widths = new float[cells.size()];
            for (int c = 0; c < widths.length; c++) {
                var cell = cells.get(c);
                widths[c] = cell.width() < 0 ? Math.min(right - left, cell.control().measure(ctx, Constraints.UNBOUNDED).width()) : cell.width();
                free -= widths[c];
                if (cell.width() == 0) shares++;
            }
            if (shares > 0 && free / shares < LEAST) {
                // A small window: the wide cells give until all are alike.
                int wide = 0;
                float room = free;
                for (float width : widths) {
                    if (width > LEAST) {
                        wide++;
                        room += width;
                    }
                }
                float even = (float) Math.floor(room / (shares + wide));
                if (wide > 0 && even > free / shares) {
                    free = even * shares;
                    for (int c = 0; c < widths.length; c++) if (widths[c] > LEAST) widths[c] = Math.min(even, widths[c]);
                }
            }
            float x = left, y = b.y() + i * STEP - scroll + 2;
            for (int c = 0; c < widths.length; c++) {
                float w = cells.get(c).width() == 0 ? (float) Math.floor(free / shares) : widths[c];
                cells.get(c).control().setBounds(new Rect(x, y, Math.max(0, w), CONTROL), ctx);
                x += w + GAP;
            }
        }
    }

    private int rowOf(Component control) {
        for (int i = 0; i < rows.size(); i++) {
            for (Cell cell : rows.get(i).cells()) if (cell.control() == control) return i;
        }
        return -1;
    }

    private void scrollTo(float value, UiContext ctx) {
        scroll = value;
        arrange(ctx);
        repaint();
    }

    @Override
    public boolean onScroll(float x, float y, float amount) {
        float before = scroll;
        scroll = Math.clamp(scroll - amount * STEP, 0, most());
        relayout();
        return scroll != before;
    }

    /** Up and Down go through the rows, as in any form. */
    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() != Key.UP && event.key() != Key.DOWN || uiRoot() == null) return false;
        int at = rowOf(uiRoot().focused());
        for (int i = at + (event.key() == Key.UP ? -1 : 1); at >= 0 && i >= 0 && i < rows.size(); i += event.key() == Key.UP ? -1 : 1) {
            for (Cell cell : rows.get(i).cells()) {
                if (!cell.control().focusable()) continue;
                uiRoot().focus(cell.control());
                return true;
            }
        }
        return true;
    }

    private Rect thumb() {
        Rect b = bounds();
        float h = Math.max(16, b.height() * b.height() / (rows.size() * STEP));
        return new Rect(b.right() - 3, b.y() + (b.height() - h) * scroll / Math.max(1, most()), 2, h);
    }

    @Override
    protected boolean claimsPoint(float x, float y) {
        return most() > 0 && x >= bounds().right() - GUTTER;
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        dragging = claimsPoint(event.x(), event.y());
        if (dragging) onPointerDrag(event);
        return dragging;
    }

    @Override
    public void onPointerDrag(PointerEvent event) {
        if (!dragging) return;
        Rect b = bounds();
        float h = thumb().height();
        scroll = Math.clamp((event.y() - b.y() - h / 2) / Math.max(1, b.height() - h), 0, 1) * most();
        relayout();
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        Component focused = uiRoot() == null ? null : uiRoot().focused();
        if (focused != shownFocus && (uiRoot() == null || !uiRoot().pressed())) {
            shownFocus = focused;
            int at = rowOf(focused);
            if (at >= 0) {
                float top = at * STEP;
                if (top < scroll) scrollTo(top, ctx);
                else if (top + STEP > scroll + b.height()) scrollTo(top + STEP - b.height(), ctx);
            }
        }
        out.pushClip(b.x() - 2, b.y(), b.width() + 2, b.height());
        for (int i = 0; i < rows.size(); i++) {
            float y = b.y() + i * STEP - scroll + 2;
            if (y + STEP < b.y() || y > b.bottom()) continue;
            out.text(rows.get(i).label(), b.x(), y + 4, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            for (Cell cell : rows.get(i).cells()) cell.control().paint(out, ctx);
        }
        out.popClip();
        if (most() <= 0) return;
        if (scroll < most() - 0.5f) {
            int to = theme.color(ThemeTokens.SURFACE);
            out.fillGradient(b.x() - 2, b.bottom() - 10, b.width() - GUTTER + 4, 10, 0, to & 0xFFFFFF, Colors.withAlpha(to, 150), 0.6f, to);
        }
        // Always there, so it is plain that more rows follow.
        Rect thumb = thumb();
        out.fillRect(b.right() - 3, b.y(), 2, b.height(), 0, theme.color(ThemeTokens.SURFACE_SUNKEN));
        out.fillRect(thumb.x(), thumb.y(), 2, thumb.height(), 0, theme.color(dragging ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED));
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        dragging = false;
        repaint();
    }
}
