package io.github.maltenn.skyblockultimate.core.ui.page;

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
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Things to tick, one option for all of them and what to do with them. It stands over the list of a {@link ListPage}. */
public final class TickPanel extends Component {
    static final float ROW_H = 18;

    /** @param detail at the right end, quiet, or in the warning colour with {@code warn} */
    public record Item(String name, String detail, boolean warn) {}

    private final String title;
    private final String optionName;
    private final Component option;
    private final List<Button> buttons;
    private final Runnable changed;
    private final ScrollList rows = adopt(new ScrollList(0, ROW_H, Row::new).gutter(8));
    private final Set<Integer> off = new HashSet<>();
    private List<Item> items = List.of();
    private String line = "";
    private boolean wrong;

    /**
     * @param option a control for all of it, or null
     * @param buttons the main one, the way back, then what stands left of the main one
     * @param changed something was ticked or unticked
     */
    public TickPanel(String title, String optionName, Component option, List<Button> buttons, Runnable changed) {
        this.title = title;
        this.optionName = optionName;
        this.option = option == null ? null : adopt(option);
        this.buttons = List.copyOf(buttons);
        this.changed = changed;
        this.buttons.forEach(this::adopt);
        buttons.getFirst().primary();
    }

    /** The same things with new details keep their ticks. */
    public void items(List<Item> next) {
        if (next.size() != items.size()) off.clear();
        boolean same = next.size() == items.size();
        items = List.copyOf(next);
        if (!same) rows.setCount(items.size());
        repaint();
    }

    public boolean ticked(int index) {
        return !off.contains(index);
    }

    /** What it says under the title. */
    public void line(String text, boolean warn) {
        line = text;
        wrong = warn;
        repaint();
    }

    public String line() {
        return line;
    }

    private void turn(int index) {
        if (!off.remove(index)) off.add(index);
        changed.run();
        repaint();
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return title + (line.isEmpty() ? "" : ", " + line);
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(List.of(rows));
        if (option != null) all.add(option);
        all.addAll(buttons.reversed());
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        // The buttons lie in the foot of the sheet, whose band begins above them.
        float foot = b.bottom() - SheetFrame.CONTROL, x = b.right();
        for (int i = 0; i < buttons.size(); i++) {
            Button button = buttons.get(i);
            float w = Math.max(48, button.measure(ctx, Constraints.UNBOUNDED).width() + 2);
            if (i == 1) {
                button.setBounds(new Rect(b.x(), foot, w, SheetFrame.CONTROL), ctx);
                continue;
            }
            x -= w;
            button.setBounds(new Rect(x, foot, w, SheetFrame.CONTROL), ctx);
            x -= 5;
        }
        float end = foot - (SheetFrame.FOOT - SheetFrame.CONTROL) / 2 - 7;
        if (option != null) {
            end -= 16;
            float from = b.x() + ctx.measurer().width(optionName, TextStyle.BODY) + 10;
            float need = option.measure(ctx, Constraints.UNBOUNDED).width();
            option.setBounds(new Rect(from, end, Math.min(b.right() - from, Math.max(need, option instanceof
                    io.github.maltenn.skyblockultimate.core.ui.widget.Toggle ? 0 : 300)), 16), ctx);
            end -= 5;
        }
        rows.setBounds(new Rect(b.x(), b.y() + 27, b.width(), Math.max(ROW_H, end - b.y() - 27)), ctx);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        text(out, ctx, title, b.x(), b.y(), b.width(), TextStyle.MEDIUM, ThemeTokens.TEXT);
        text(out, ctx, line, b.x(), b.y() + 12, b.width(), TextStyle.CAPTION, wrong ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED);
        Rect list = rows.bounds();
        Surfaces.fill(out, ctx.theme(), Surfaces.Kind.SUNKEN, list.x() - 1, list.y() - 1, list.width() + 2, list.height() + 2,
                Surfaces.round(ctx.theme(), 2), ctx.theme().color(ThemeTokens.SURFACE_SUNKEN));
        for (Component child : children()) child.paint(out, ctx);
        if (option != null) text(out, ctx, optionName, b.x(), option.bounds().y() + 4, b.width(), TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    private final class Row extends Component {
        private final int index;

        Row(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.TOGGLE;
        }

        @Override
        public String label() {
            return index >= items.size() ? "" : items.get(index).name() + ", " + items.get(index).detail();
        }

        @Override
        public String valueText() {
            return ticked(index) ? "on" : "off";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(ROW_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            turn(index);
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            turn(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= items.size()) return;
            Rect b = bounds();
            var item = items.get(index);
            boolean on = ticked(index);
            Marks.row(out, ctx.theme(), b, false, isHovered() || focusVisible());
            out.strokeRect(b.x() + 6, b.y() + 5, 8, 8, 1, 0, ctx.theme().color(on ? ThemeTokens.ACCENT_TEXT : ThemeTokens.TEXT_MUTED));
            if (on) out.fillRect(b.x() + 8, b.y() + 7, 4, 4, 0, ctx.theme().color(ThemeTokens.ACCENT_TEXT));
            float room = b.width() * 0.55f;
            String detail = Marks.fit(ctx, item.detail(), room, TextStyle.BODY);
            float w = ctx.measurer().width(detail, TextStyle.BODY);
            text(out, ctx, detail, b.right() - w - 6, b.y() + 4, w + 2, TextStyle.BODY,
                    !on ? ThemeTokens.TEXT_DISABLED : item.warn() ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED);
            text(out, ctx, item.name(), b.x() + 20, b.y() + 4, b.width() - w - 34, TextStyle.BODY,
                    on ? ThemeTokens.TEXT : ThemeTokens.TEXT_DISABLED);
        }
    }
}
