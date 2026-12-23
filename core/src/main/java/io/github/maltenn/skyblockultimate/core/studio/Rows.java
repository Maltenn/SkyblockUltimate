package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.List;
import java.util.function.IntConsumer;

/** A list to choose one row from, by click or with Up, Down and Enter. It takes the focus as one control. */
final class Rows extends Component {
    /**
     * @param second a second line under the name, or empty
     * @param end a word at the right, or empty
     * @param warn whether that word says something is wrong
     */
    record Item(String name, String second, String end, boolean warn) {
    }

    private final String label;
    private final float height;
    private final IntConsumer move;
    private final IntConsumer take;
    private final boolean clickTakes;
    private final ScrollList list;
    private List<Item> items = List.of();
    private int at;

    /**
     * @param move the row the keys went to or that was clicked
     * @param take Enter on a row, or a click too when {@code clickTakes}
     */
    Rows(String label, float height, IntConsumer move, IntConsumer take, boolean clickTakes) {
        this.label = label;
        this.height = height;
        this.move = move;
        this.take = take;
        this.clickTakes = clickTakes;
        list = adopt(new ScrollList(0, height, Line::new).gutter(8));
    }

    void set(List<Item> value, int chosen) {
        boolean same = value.size() == items.size();
        items = List.copyOf(value);
        if (!same) list.setCount(items.size());
        boolean moved = at != chosen;
        at = chosen;
        if (at >= 0 && (moved || !same)) list.reveal(at);
        repaint();
    }

    int at() {
        return at;
    }

    int liveRows() {
        return list.liveRows();
    }

    /** Where a row is drawn, for the tests. */
    Rect row(int index) {
        list.reveal(index);
        if (uiRoot() != null) uiRoot().layout();
        return list.row(index).bounds();
    }

    @Override
    public Role role() {
        return Role.LIST;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public String valueText() {
        if (at < 0 || at >= items.size()) return "";
        var item = items.get(at);
        return item.name() + (item.second().isEmpty() ? "" : ", " + item.second()) + (item.end().isEmpty() ? "" : ", " + item.end());
    }

    @Override
    public boolean focusable() {
        return !items.isEmpty();
    }

    @Override
    public List<Component> children() {
        return List.of(list);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(150), c.clampHeight(items.size() * height));
    }

    @Override
    protected void arrange(UiContext ctx) {
        boolean first = list.bounds().height() == 0;
        list.setBounds(bounds(), ctx);
        // Before it had a size there was no telling what is in view.
        if (first && at >= 0) list.reveal(at);
    }

    @Override
    public boolean onKey(KeyEvent event) {
        int to = switch (event.key()) {
            case UP -> at - 1;
            case DOWN -> at + 1;
            case PAGE_UP -> at - 6;
            case PAGE_DOWN -> at + 6;
            case HOME -> 0;
            case END -> items.size() - 1;
            default -> Integer.MIN_VALUE;
        };
        if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
            if (at >= 0) take.accept(at);
            return true;
        }
        if (to == Integer.MIN_VALUE) return false;
        to = Math.clamp(to, 0, items.size() - 1);
        if (to != at) go(to);
        return true;
    }

    private void go(int to) {
        at = to;
        list.reveal(to);
        repaint();
        move.accept(to);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, b.x() - 1, b.y() - 1, b.width() + 2, b.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        list.paint(out, ctx);
        if (focusVisible()) Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), Surfaces.round(theme, 2));
    }

    private final class Line extends Component {
        private final int index;

        Line(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return items.get(index).name();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(150), c.clampHeight(height));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) return false;
            Rows.this.requestFocus();
            // Leaving a field can make the list shorter, when a command removed one meanwhile.
            if (index >= items.size()) return true;
            go(index);
            if (clickTakes) take.accept(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= items.size()) return;
            Rect b = bounds();
            var theme = ctx.theme();
            var item = items.get(index);
            Marks.row(out, theme, b, index == at, isHovered());
            float ew = ctx.measurer().width(item.end(), TextStyle.CAPTION);
            float room = b.width() - 12 - (ew > 0 ? ew + 4 : 0);
            draw(out, ctx, item.name(), b.x() + 7, b.y() + 4, room, TextStyle.BODY, index == at ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            if (ew > 0) draw(out, ctx, item.end(), b.right() - 5 - ew, b.y() + 5, ew + 1, TextStyle.CAPTION, item.warn() ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED);
            if (!item.second().isEmpty()) draw(out, ctx, item.second(), b.x() + 7, b.y() + 15, b.width() - 12, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        }

        private void draw(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
            out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
        }
    }
}
