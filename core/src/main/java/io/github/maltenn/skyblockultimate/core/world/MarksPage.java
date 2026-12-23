package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.world.MarkList;
import io.github.maltenn.skyblockultimate.api.world.MarkList.Entry;
import io.github.maltenn.skyblockultimate.api.world.MarkList.Field;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.Swatch;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Saved marks as one screen: the list left, how the chosen one looks right. What can be changed comes
 * from the {@link MarkList}, so waypoints and room marks share it. Changes show in the world at once.
 */
@SuppressWarnings("this-escape")
public class MarksPage extends Component {
    static final float MAX_W = 460, MAX_H = 230, PAD = 8, LIST_W = 150, ROW_H = 18, STEP = 24;
    /** Fainter than this a marker is as good as gone, and the look has its own switch for that. */
    static final int FAINTEST = 10;
    /** A strip holds this many options, more open as a menu. */
    private static final int STRIP = 5;
    private static final int[] COLORS = {0xFF7AA2F7, 0xFF55FFFF, 0xFF55FF55, 0xFFFFFF55, 0xFFFFAA00, 0xFFFF5555, 0xFFFF55FF, 0xFFFFFFFF};

    /** One line of the right side. */
    private record Control(String id, String name, Component main, List<Dot> dots) {}

    /** A line of the list: a mark, or the heading of a group with {@code entry} -1. */
    private record Line(int entry, String group, boolean shown) {}

    private final MarkList list;
    private final ScrollList rows = adopt(new ScrollList(0, ROW_H, Row::new).gutter(8));
    private final Button delete = adopt(new Button("Delete", this::delete));
    private List<Entry> shown = List.of();
    private List<Line> lines = List.of();
    private List<Control> controls = List.of();
    private int chosen;
    private Rect sheet = Rect.EMPTY;

    public MarksPage(MarkList list) {
        this.list = list;
        refresh();
        select(0);
    }

    private void refresh() {
        shown = list.entries();
        var next = new ArrayList<Line>();
        String group = "";
        for (int i = 0; i < shown.size(); i++) {
            var entry = shown.get(i);
            if (!entry.group().equals(group)) {
                group = entry.group();
                next.add(new Line(-1, group, entry.shown()));
            }
            next.add(new Line(i, group, entry.shown()));
        }
        lines = List.copyOf(next);
        rows.setCount(lines.size());
    }

    public void select(int index) {
        chosen = Math.clamp(index, 0, Math.max(0, shown.size() - 1));
        var entry = entry();
        delete.setEnabled(entry != null);
        String inUse = controls.stream().filter(c -> c.main().isFocused() || c.dots().stream().anyMatch(Component::isFocused)).map(Control::id).findFirst().orElse(null);
        // New controls, since a value set on the old ones would count as the player's own choice.
        controls = entry == null ? List.of() : entry.fields().stream().map(this::control).toList();
        // The old one is off the page but would still take the keys, and change this mark with that text.
        if (inUse != null) focus(inUse);
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).entry() == chosen) rows.reveal(i);
        relayout();
    }

    private void focus(String field) {
        var root = uiRoot();
        if (root != null) root.focus(control(field));
    }

    private Control control(Field field) {
        var dots = new ArrayList<Dot>();
        Component main = switch (field.type()) {
            case TEXT -> new TextField(field.name(), typed(field.value()), text -> change(field.id(), text));
            case PERCENT -> new Slider(field.name(), FAINTEST, 100, 5, percent(field.value()),
                    value -> change(field.id(), Long.toString(Math.round(value)))).showValue();
            case CHOICE -> {
                var values = field.options().stream().map(MarkList.Option::value).toList();
                java.util.function.Function<String, String> names = value -> field.options().get(values.indexOf(value)).name();
                yield values.size() <= STRIP
                        ? new Segmented(field.name(), values, names, field.value(), value -> change(field.id(), value))
                        : new Dropdown(field.name(), values, names, field.value(), value -> change(field.id(), value));
            }
            case COLOR -> {
                var hex = new TextField(field.name(), typed(field.value()), text -> {
                    // While six digits are not there yet the old colour stays.
                    if (text.isBlank() || Swatch.parse(text).isPresent()) change(field.id(), text.strip());
                });
                for (int argb : COLORS) dots.add(adopt(new Dot(argb, hex)));
                yield hex;
            }
        };
        return new Control(field.id(), field.name(), adopt(main), List.copyOf(dots));
    }

    private static TextEditState typed(String text) {
        var state = new TextEditState();
        state.setText(text);
        return state;
    }

    private static double percent(String value) {
        try {
            return Math.clamp(Integer.parseInt(value), FAINTEST, 100);
        } catch (NumberFormatException damaged) {
            return 100;
        }
    }

    /** The chosen mark, or null when there is none. */
    public final Entry entry() {
        return shown.isEmpty() ? null : shown.get(chosen);
    }

    /** The control of one field of the chosen mark, or null. */
    public final Component control(String field) {
        return controls.stream().filter(c -> c.id().equals(field)).map(Control::main).findFirst().orElse(null);
    }

    private void change(String field, String value) {
        var before = entry();
        if (before == null) return;
        list.set(before.id(), field, value);
        reread(before.id());
        var after = entry();
        if (after == null || !after.id().equals(before.id()) || controls.size() != after.fields().size()
                || before.fields().size() != after.fields().size()) return;
        // One field can move another, as a kind brings its own marker. The one in use stays as it is.
        var next = new ArrayList<>(controls);
        for (int i = 0; i < next.size(); i++) {
            var now = after.fields().get(i);
            if (next.get(i).id().equals(now.id()) && !now.id().equals(field) && !now.equals(before.fields().get(i))) next.set(i, control(now));
        }
        if (next.equals(controls)) return;
        controls = List.copyOf(next);
        relayout();
    }

    /** Reads the list again and stays on the same mark, wherever it went. */
    private void reread(String id) {
        refresh();
        int at = -1;
        for (int i = 0; i < shown.size(); i++) if (shown.get(i).id().equals(id)) at = i;
        if (at < 0) select(chosen);
        else chosen = at;
        repaint();
    }

    private void delete() {
        var gone = entry();
        if (gone == null) return;
        list.remove(gone.id());
        refresh();
        select(chosen);
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return list.title() + (entry() == null ? ", none here" : ", " + entry().name());
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(List.of(rows));
        for (var control : controls) {
            all.addAll(control.dots());
            all.add(control.main());
        }
        all.add(delete);
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float w = Math.round(Math.min(MAX_W, b.width() - 16)), h = Math.round(Math.min(MAX_H, b.height() - 12));
        sheet = new Rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - h) / 2), w, h);
        float top = sheet.y() + 28, bottom = sheet.bottom() - PAD, right = sheet.right() - PAD;
        float listW = Math.min(LIST_W, Math.round(w * 0.35f));
        rows.setBounds(new Rect(sheet.x() + PAD, top, listW, bottom - top), ctx);
        float cx = valuesX(ctx), y = top + 30;
        for (int i = 0; i < controls.size(); i++) {
            var control = controls.get(i);
            float at = y + i * STEP;
            if (control.dots().isEmpty()) {
                control.main().setBounds(new Rect(cx, at, right - cx, 16), ctx);
                continue;
            }
            float colorW = 52, step = Math.min(18, (right - cx - colorW - 4) / control.dots().size());
            for (int d = 0; d < control.dots().size(); d++) control.dots().get(d).setBounds(new Rect(cx + d * step, at, 16, 16), ctx);
            control.main().setBounds(new Rect(right - colorW, at, colorW, 16), ctx);
        }
        delete.setBounds(new Rect(right - 52, bottom - 18, 52, 18), ctx);
    }

    private float valuesX(UiContext ctx) {
        float widest = 0;
        for (var control : controls) widest = Math.max(widest, ctx.measurer().width(control.name(), TextStyle.BODY));
        return rows.bounds().right() + PAD + widest + 10;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case UP -> select(chosen - 1);
            case DOWN -> select(chosen + 1);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Theme theme = ctx.theme();
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        out.text(list.title(), sheet.x() + PAD, sheet.y() + 9, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        Rect box = rows.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, box.x() - 1, box.y() - 1, box.width() + 2, box.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        var mark = entry();
        if (mark == null) {
            text(out, ctx, "None here", box.x() + 6, box.y() + 6, box.width() - 12, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            text(out, ctx, list.hint(), box.right() + PAD + 2, box.y() + 6,
                    sheet.right() - box.right() - 2 * PAD, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            return;
        }
        for (Component child : children()) child.paint(out, ctx);
        float x = box.right() + PAD + 2, width = sheet.right() - PAD - x;
        text(out, ctx, mark.name(), x, box.y(), width, TextStyle.MEDIUM, ThemeTokens.TEXT);
        text(out, ctx, mark.detail(), x, box.y() + 12, width, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        for (var control : controls) {
            text(out, ctx, control.name(), x, control.main().bounds().y() + 4, width, TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
        }
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    /** One colour to pick. */
    private final class Dot extends Component {
        private final int argb;
        private final TextField color;

        Dot(int argb, TextField color) {
            this.argb = argb;
            this.color = color;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return String.format(Locale.ROOT, "Colour %06X", argb & 0xFFFFFF);
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(16), c.clampHeight(16));
        }

        private void pick() {
            color.setText(String.format(Locale.ROOT, "%06X", argb & 0xFFFFFF));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            pick();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            pick();
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean now = entry() != null && (entry().argb() & 0xFFFFFF) == (argb & 0xFFFFFF);
            float inset = now ? 2 : isHovered() ? 2 : 3;
            if (now || focusVisible()) out.strokeRect(b.x(), b.y(), 16, 16, 1, 0, theme.color(ThemeTokens.FOCUS_RING));
            out.fillRect(b.x() + inset, b.y() + inset, 16 - 2 * inset, 16 - 2 * inset, 0, argb);
        }
    }

    private final class Row extends Component {
        private final int index;

        Row(int index) {
            this.index = index;
        }

        private Line line() {
            return lines.get(index);
        }

        @Override
        public Role role() {
            return line().entry() < 0 ? Role.TOGGLE : Role.BUTTON;
        }

        @Override
        public String label() {
            return line().entry() < 0 ? line().group() : shown.get(line().entry()).name();
        }

        @Override
        public String valueText() {
            return line().entry() >= 0 ? "" : line().shown() ? "on" : "off";
        }

        @Override
        public boolean focusable() {
            return line().entry() < 0;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(LIST_W), c.clampHeight(ROW_H));
        }

        private void press() {
            if (line().entry() >= 0) {
                select(line().entry());
                return;
            }
            var before = entry();
            list.show(line().group(), !line().shown());
            if (before != null) reread(before.id());
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            press();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            press();
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= lines.size()) return;
            Rect b = bounds();
            var line = line();
            if (line.entry() < 0) {
                String state = line.shown() ? "On" : "Off";
                float w = ctx.measurer().width(state, TextStyle.MEDIUM);
                if (isHovered() || focusVisible()) Marks.row(out, ctx.theme(), b, false, true);
                text(out, ctx, line.group(), b.x() + 6, b.y() + 5, b.width() - w - 16, TextStyle.MEDIUM, ThemeTokens.ACCENT_TEXT);
                text(out, ctx, state, b.right() - w - 5, b.y() + 5, w + 2, TextStyle.MEDIUM,
                        line.shown() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED);
                return;
            }
            boolean selected = line.entry() == chosen;
            Marks.row(out, ctx.theme(), b, selected, isHovered());
            var mark = shown.get(line.entry());
            out.fillRect(b.x() + 7, b.y() + 5, 8, 8, 0, line.shown() ? mark.argb() : mark.argb() & 0xFFFFFF | 0x50000000);
            text(out, ctx, mark.name(), b.x() + 20, b.y() + 4, b.width() - 24, TextStyle.BODY,
                    !line.shown() ? ThemeTokens.TEXT_MUTED : selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        }
    }
}
