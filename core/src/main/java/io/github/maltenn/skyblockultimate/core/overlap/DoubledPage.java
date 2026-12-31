package io.github.maltenn.skyblockultimate.core.overlap;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.overlap.DoubledFeatures.Doubled;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * What another mod does too ({@code /sbu doubles}): ours with a switch each, and what it is called over there.
 * The rows stay while the page is open, so a switch can be put back.
 */
@SuppressWarnings("this-escape")
public final class DoubledPage extends Component implements CloseButton.Host {
    private static final float MAX_W = 440, MAX_H = 250, ROW_H = 20, HINT_H = 14;

    private final DoubledFeatures model;
    private final Overlaps.Found found;
    private final UnaryOperator<String> names;
    private final List<Doubled> rows;
    private final ScrollList list = adopt(new ScrollList(0, ROW_H, Row::new).gutter(8));
    private final Button off = adopt(new Button("Turn ours off", () -> all(false)));
    private final Button on = adopt(new Button("Turn ours on", () -> all(true)));
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    private Rect sheet = Rect.EMPTY;

    /** @param names our feature's id to its name for people */
    public DoubledPage(DoubledFeatures model, UnaryOperator<String> names) {
        this.model = model;
        this.names = names;
        found = model.found();
        rows = model.list(found).stream()
                .sorted(Comparator.comparing(Doubled::gone).reversed().thenComparing(d -> names.apply(d.feature()), String.CASE_INSENSITIVE_ORDER))
                .toList();
        list.setCount(rows.size());
    }

    public List<Doubled> rows() {
        return rows;
    }

    private void all(boolean on) {
        // Ours that does more than theirs goes off by its own switch only.
        model.set(on ? rows : rows.stream().filter(row -> !row.part()).toList(), on, found);
        list.setCount(0);
        list.setCount(rows.size());
        relayout();
    }

    /** What the player has to know to use this, in one line. */
    private String hint() {
        if (rows.isEmpty()) {
            return found.mods().isEmpty() ? "SkyHanni, Skyblocker and SBO are not installed"
                    : "Nothing is doubled with " + found.mods().stream().map(m -> m.title).collect(Collectors.joining(", "));
        }
        return "Each switch is ours. To keep ours, turn theirs off"
                + (found.mods().isEmpty() ? "" : ": " + found.mods().stream().map(m -> m.command).collect(Collectors.joining(", ")));
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    @Override
    public Rect sheetBounds() {
        return sheet;
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return "Doubled features. " + hint();
    }

    @Override
    public List<Component> children() {
        return rows.isEmpty() ? List.of(close) : List.of(list, off, on, close);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        sheet = SheetFrame.centred(bounds(), MAX_W, rows.isEmpty() ? 70 : MAX_H);
        frame.place(sheet, null, !rows.isEmpty(), ctx);
        frame.bar("Doubled features", rows.isEmpty() ? "" : Integer.toString(rows.size()), null, List.of(), ctx);
        if (rows.isEmpty()) return;
        frame.foot(List.of(off, on), null, null, ctx);
        Rect body = frame.body();
        list.setBounds(new Rect(body.x(), body.y() + HINT_H, body.width(), Math.max(0, body.height() - HINT_H)), ctx);
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        frame.paint(out, ctx);
        close.paint(out, ctx);
        Rect body = frame.body();
        text(out, ctx, hint(), body.x(), body.y(), body.width(), TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        if (rows.isEmpty()) return;
        list.paint(out, ctx);
        off.paint(out, ctx);
        on.paint(out, ctx);
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    private final class Row extends Component {
        private final Doubled row;
        private final Toggle toggle;

        Row(int index) {
            row = rows.get(index);
            toggle = adopt(new Toggle(names.apply(row.feature()) + ", " + String.join(", ", row.theirs()),
                    model.isOn(row.feature()), on -> model.set(List.of(row), on, found), true));
        }

        @Override
        public List<Component> children() {
            return List.of(toggle);
        }

        @Override
        public String label() {
            return toggle.label();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(MAX_W), c.clampHeight(ROW_H));
        }

        @Override
        protected void arrange(UiContext ctx) {
            Rect b = bounds();
            float w = toggle.measure(ctx, Constraints.UNBOUNDED).width();
            toggle.setBounds(new Rect(b.right() - w - 4, b.y() + (ROW_H - 16) / 2, w, 16), ctx);
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) return false;
            toggle.flip();
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Marks.row(out, ctx.theme(), b, false, hoverWithin());
            float room = toggle.bounds().x() - b.x() - 18;
            float ours = Math.round(room * 0.45f);
            text(out, ctx, names.apply(row.feature()), b.x() + 6, b.y() + 6, ours, TextStyle.BODY, ThemeTokens.TEXT);
            text(out, ctx, (row.part() ? "In part · " : "") + String.join(" · ", row.theirs()), b.x() + 12 + ours, b.y() + 6, room - ours, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            toggle.paint(out, ctx);
        }
    }
}
