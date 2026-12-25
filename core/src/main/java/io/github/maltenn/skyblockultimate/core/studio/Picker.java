package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.studio.Names.Entry;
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
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** One of many values or events: searched by any word, grouped by feature, each with what it says now. */
final class Picker extends Component {
    private static final float ROW = 18;
    /** An entry can stand in two of them. One without a name is only searched, never listed. */
    record Group(String name, List<Entry> entries) {
    }

    private record Line(Entry entry, String heading) {
    }

    private final String title;
    private final List<Group> groups;
    private final BiFunction<Entry, String, String> now;
    private final BiConsumer<Entry, String> use;
    private final TextField search = adopt(new TextField("Search", new TextEditState(), ignored -> filter()).searchGlass());
    private final ScrollList rows = adopt(new ScrollList(0, ROW, Row::new).gutter(8));
    private final Button pick;
    private final Button back;
    private final boolean formats;
    private List<Line> lines = List.of();
    private Entry chosen;
    /** An entry can stand twice, so its row is kept too. */
    private int chosenRow = -1;
    private String format = "";
    private Segmented as;

    /**
     * @param formats whether a number can be written in more than one way here
     * @param now what an entry says at the moment in a format, or empty
     */
    Picker(String title, String button, List<Group> groups, boolean formats, BiFunction<Entry, String, String> now,
           BiConsumer<Entry, String> use, Runnable close) {
        this.title = title;
        this.groups = groups;
        this.formats = formats;
        this.now = now;
        this.use = use;
        pick = adopt(new Button(button, this::use));
        back = adopt(new Button("Back", close));
        filter();
    }

    TextField search() {
        return search;
    }

    /** The entry that the button takes, or null. */
    Entry chosen() {
        return chosen;
    }

    /** Starts on the entry that is in use now. One that is not listed is searched. */
    void start(String id) {
        if (!choose(id) && groups.stream().anyMatch(g -> g.entries().stream().anyMatch(e -> e.id().equals(id)))) {
            search.setText(id);
            choose(id);
        }
    }

    private boolean choose(String id) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).entry() != null && lines.get(i).entry().id().equals(id)) {
                choose(lines.get(i).entry(), i);
                return true;
            }
        }
        return false;
    }

    private void filter() {
        String query = search == null ? "" : search.state().text().strip();
        var next = new ArrayList<Line>();
        if (query.isEmpty()) {
            for (Group group : groups) {
                if (group.entries().isEmpty() || group.name().isEmpty()) continue;
                next.add(new Line(null, group.name()));
                group.entries().forEach(e -> next.add(new Line(e, "")));
            }
        } else {
            record Hit(Entry entry, int rank) {}
            groups.stream().flatMap(g -> g.entries().stream()).distinct().map(e -> new Hit(e, Names.rank(e, query)))
                    .filter(h -> h.rank() >= 0).sorted(Comparator.comparingInt(Hit::rank)).forEach(h -> next.add(new Line(h.entry(), "")));
        }
        lines = List.copyOf(next);
        rows.setCount(lines.size());
        rows.scrollTo(0);
        chosenRow = -1;
        choose(null, -1);
        step(1);
        rows.scrollTo(0);
    }

    private void choose(Entry entry, int row) {
        chosen = entry;
        chosenRow = row;
        pick.setEnabled(entry != null);
        as = null;
        if (entry != null) {
            format = Samples.format(entry);
            var ways = formats ? Samples.formats(entry.kind()) : List.<String>of();
            if (ways.size() > 1) {
                as = adopt(new Segmented("Show as", ways, way -> {
                    String live = now.apply(entry, way);
                    return live.isEmpty() || live.equals("-") || live.equals("0") || live.equals("0s") ? Samples.text(entry.kind() == Names.Kind.TIME ? 760L : 1_250_000L, way) : live;
                }, format, way -> format = way));
            }
        }
        if (row >= 0) rows.reveal(row);
        relayout();
    }

    private void use() {
        if (chosen != null) use.accept(chosen, format);
    }

    private void step(int by) {
        int from = chosenRow;
        for (int i = from + by; i >= 0 && i < lines.size(); i += by) {
            if (lines.get(i).entry() != null) {
                choose(lines.get(i).entry(), i);
                return;
            }
        }
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        if (chosen == null) return title + ", nothing found";
        String value = now.apply(chosen, format);
        return title + ", " + chosen.full() + (value.isEmpty() ? "" : ", now " + value);
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(List.of(search, rows));
        if (as != null) all.add(as);
        all.add(pick);
        all.add(back);
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float head = ctx.measurer().width(title, TextStyle.TITLE) + 12;
        search.setBounds(Form.rect(b.x() + head, b.y() - 2, b.width() - head, 18), ctx);
        float foot = b.bottom() - 18;
        rows.setBounds(Form.rect(b.x(), b.y() + 22, b.width(), foot - 6 - b.y() - 22), ctx);
        back.setBounds(Form.rect(b.right() - 48, foot, 48, 18), ctx);
        pick.setBounds(Form.rect(b.right() - 48 - 4 - 56, foot, 56, 18), ctx);
        if (as != null) {
            float w = Math.min(as.measure(ctx, Constraints.UNBOUNDED).width(), b.width() * 0.42f);
            as.setBounds(Form.rect(pick.bounds().x() - 8 - w, foot + 1, w, 16), ctx);
        }
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case UP -> step(-1);
            case DOWN -> step(1);
            case PAGE_UP, PAGE_DOWN -> {
                for (int i = 0; i < 6; i++) step(event.key() == Key.PAGE_UP ? -1 : 1);
            }
            case ENTER -> use();
            case ESCAPE -> {
                if (search.state().text().isEmpty()) return false;
                search.setText("");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Typing anywhere searches. */
    @Override
    public boolean onChar(int codePoint) {
        search.requestFocus();
        return search.onChar(codePoint);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        out.text(title, b.x(), b.y() + 1, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        Rect list = rows.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, list.x() - 1, list.y() - 1, list.width() + 2, list.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        for (Component child : children()) child.paint(out, ctx);
        float foot = pick.bounds().y();
        if (chosen == null) {
            text(out, ctx, "No match", list.x() + 6, list.y() + 6, list.width() - 12, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            return;
        }
        float right = as == null ? pick.bounds().x() : as.bounds().x();
        text(out, ctx, chosen.id(), b.x(), foot + 6, right - 8 - b.x(), TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
    }

    /** The same in up to two lines around the middle of a foot or head this high. */
    static void lines(DrawList out, UiContext ctx, String text, float x, float middle, float width, ColorRef color) {
        var lines = SharePreview.wrap(ctx, text, width, TextStyle.CAPTION);
        if (lines.size() == 1) {
            text(out, ctx, text, x, middle - 4, width, TextStyle.CAPTION, color);
            return;
        }
        text(out, ctx, lines.getFirst().strip(), x, middle - 9, width, TextStyle.CAPTION, color);
        text(out, ctx, String.join("", lines.subList(1, lines.size())), x, middle, width, TextStyle.CAPTION, color);
    }

    static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    private final class Row extends Component {
        private final Line line;
        private final int index;

        Row(int index) {
            this.index = index;
            line = lines.get(index);
        }

        @Override
        public Role role() {
            return line.entry() == null ? Role.GROUP : Role.BUTTON;
        }

        @Override
        public String label() {
            return line.entry() == null ? line.heading() : line.entry().name();
        }

        @Override
        public String valueText() {
            return line.entry() == null ? "" : now.apply(line.entry(), Samples.format(line.entry()));
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(ROW));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (line.entry() == null || event.button() != PointerEvent.LEFT) return line.entry() == null;
            // A second click on it takes it.
            if (index == chosenRow) use();
            else choose(line.entry(), index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            if (line.entry() == null) {
                text(out, ctx, line.heading(), b.x() + 6, b.y() + 5, b.width() - 12, TextStyle.MEDIUM, ThemeTokens.ACCENT_TEXT);
                return;
            }
            boolean selected = index == chosenRow;
            Marks.row(out, ctx.theme(), b, selected, isHovered());
            String value = Marks.fit(ctx, TextField.grouped(valueText()), b.width() * 0.4f, TextStyle.CAPTION);
            float vw = ctx.measurer().width(value, TextStyle.CAPTION);
            float room = b.width() - vw - 20;
            String name = Marks.fit(ctx, line.entry().name(), room, TextStyle.BODY);
            float nw = ctx.measurer().width(name, TextStyle.BODY);
            out.text(name, b.x() + 7, b.y() + 4, TextStyle.BODY,
                    ctx.theme().color(selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            if (!search.state().text().isBlank() && !line.entry().group().equals(line.entry().name()) && room - nw > 30) {
                text(out, ctx, line.entry().heading(), b.x() + 7 + nw + 8, b.y() + 5, room - nw - 8, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
            }
            out.text(value, b.right() - 5 - vw, b.y() + 5, TextStyle.CAPTION,
                    ctx.theme().color(value.equals("-") ? ThemeTokens.TEXT_MUTED : ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        }
    }
}
