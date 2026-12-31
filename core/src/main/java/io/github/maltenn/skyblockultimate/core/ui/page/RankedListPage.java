package io.github.maltenn.skyblockultimate.core.ui.page;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.Action;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.State;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** A {@link RankedPage}: its list left, the picked row's details right, what to do with it along the bottom. */
@SuppressWarnings("this-escape")
public final class RankedListPage extends Component implements CloseButton.Host {
    static final float MAX_W = 520, MAX_H = 320, ROW_H = 24, GROUP_H = 15, GAP = 8, LINE_GAP = 4;
    private static final float ICON = 16;

    /** A line of the list: a row, or the heading of a group with {@code row} null. */
    private record Line(RankedPage.Row row, String group) {}

    private final RankedPage model;
    private final Consumer<MenuButton> sender;
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    private final TextField search = adopt(new TextField("Search", new TextEditState(), this::look).hint("/").searchGlass());
    private final ScrollList list = adopt(new ScrollList(0, ROW_H, this::height, ListRow::new).gutter(8));
    private final ScrollList details = adopt(new ScrollList(0, 12, this::lineHeight, DetailLine::new).gutter(8));
    private final TabRow tabs;
    private List<RankedPage.Row> rows = List.of();
    private List<Line> lines = List.of();
    private List<Action> actions = List.of();
    private List<Action> options = List.of();
    private List<Button> optionButtons = List.of();
    private List<Button> usual = List.of();
    private Button main;
    private String picked = "";
    private String words = "";
    private int tab;
    private long version;
    private List<Element> summary = List.of();
    private List<Element> facts = List.of();
    private List<LayoutNode> summaryNodes = List.of();
    private List<LayoutNode> factNodes = List.of();
    private ElementLayout layout;
    private UiContext measured;
    private float factWidth = -1;
    private Rect sheet = Rect.EMPTY;

    public RankedListPage(RankedPage model, Consumer<MenuButton> sender) {
        this.model = model;
        this.sender = sender;
        var names = model.tabs();
        tab = names.isEmpty() ? 0 : Math.clamp(model.startTab(), 0, names.size() - 1);
        tabs = names.size() < 2 ? null : adopt(new TabRow("View", names, tab, this::open));
        picked = model.start().orElse("");
        read();
    }

    /** Asks the model again when it has something new. Every tick. */
    public void refresh() {
        if (model.version() != version) read();
    }

    private void read() {
        version = model.version();
        summary = List.copyOf(model.summary(tab));
        if (tabs != null && !tabs.tabs().equals(model.tabs()) && model.tabs().size() == tabs.tabs().size()) tabs.tabs(model.tabs());
        options();
        rows = List.copyOf(model.rows(tab));
        fill();
        measured = null;
        relayout();
    }

    private void options() {
        var now = List.copyOf(model.options());
        boolean same = names(now).equals(names(options));
        options = now;
        if (same) return;
        var next = new ArrayList<Button>();
        for (int i = 0; i < now.size(); i++) {
            int at = i;
            next.add(adopt(new Button(now.get(i).label(), () -> run(options, at))));
        }
        optionButtons = List.copyOf(next);
    }

    /** The buttons beside the title, in order. */
    public List<Button> optionButtons() {
        return optionButtons;
    }

    /** The lines that fit the search. The picked row stays picked while it is there. */
    private void fill() {
        var next = new ArrayList<Line>();
        String group = "";
        for (var row : rows) {
            if (!fits(row)) continue;
            if (!row.group().equals(group)) {
                group = row.group();
                if (!group.isEmpty()) next.add(new Line(null, group));
            }
            next.add(new Line(row, group));
        }
        boolean same = next.size() == lines.size();
        lines = List.copyOf(next);
        float at = list.scroll();
        list.setCount(lines.size());
        if (same) list.scrollTo(at);
        if (indexOf(picked) < 0) {
            picked = lines.stream().filter(line -> line.row() != null).findFirst().map(line -> line.row().id()).orElse("");
        }
        detail(false);
    }

    private boolean fits(RankedPage.Row row) {
        if (words.isEmpty()) return true;
        String text = (row.name() + ' ' + row.note() + ' ' + row.group()).toLowerCase(Locale.ROOT);
        for (String word : words.split(" ")) if (!text.contains(word)) return false;
        return true;
    }

    private int indexOf(String id) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).row() != null && lines.get(i).row().id().equals(id)) return i;
        }
        return -1;
    }

    private void look(String typed) {
        words = typed.strip().toLowerCase(Locale.ROOT);
        fill();
        list.scrollTo(0);
        relayout();
    }

    private void open(int index) {
        tab = index;
        summary = List.copyOf(model.summary(tab));
        measured = null;
        rows = List.copyOf(model.rows(tab));
        picked = "";
        fill();
        list.scrollTo(0);
        relayout();
    }

    /** Goes to a row, for a click and for the tests. */
    public void pick(String id) {
        if (indexOf(id) < 0 || id.equals(picked)) return;
        picked = id;
        detail(true);
        list.reveal(indexOf(id));
        relayout();
    }

    public String picked() {
        return picked;
    }

    /** The ids of the rows in the list, in order. */
    public List<String> shown() {
        return lines.stream().filter(line -> line.row() != null).map(line -> line.row().id()).toList();
    }

    /** The buttons along the bottom, in order. */
    public List<Button> buttons() {
        var all = new ArrayList<>(usual);
        if (main != null) all.add(main);
        return all;
    }

    private void detail(boolean top) {
        facts = picked.isEmpty() ? List.of() : List.copyOf(model.details(picked));
        factWidth = -1;
        var now = picked.isEmpty() ? List.<Action>of() : List.copyOf(model.actions(picked));
        // The same buttons while only a number changed, so that a press on one is not lost.
        boolean same = names(now).equals(names(actions));
        actions = now;
        if (!same) {
            var next = new ArrayList<Button>();
            Button accent = null;
            for (int i = 0; i < now.size(); i++) {
                int at = i;
                var button = adopt(new Button(now.get(i).label(), () -> run(actions, at)));
                if (now.get(i).main() && accent == null) accent = button.primary();
                else next.add(button);
            }
            usual = List.copyOf(next);
            main = accent;
        }
        if (top) details.scrollTo(0);
    }

    private static List<String> names(List<Action> actions) {
        return actions.stream().map(action -> (action.main() ? "!" : "") + action.label()).toList();
    }

    private void run(List<Action> from, int index) {
        if (index >= from.size()) return;
        Action action = from.get(index);
        if (action.local().isPresent()) {
            action.local().get().run();
            refresh();
        } else {
            sender.accept(action.command().orElseThrow());
        }
    }

    private double height(int index) {
        return lines.get(index).row() == null ? GROUP_H : ROW_H;
    }

    private double lineHeight(int index) {
        return index < factNodes.size() ? factNodes.get(index).height() + LINE_GAP : 0;
    }

    private List<LayoutNode> nodes(List<Element> elements, float width) {
        // As wide as the place, so that values stand at its right edge.
        return elements.stream().map(element -> layout.layout(element, new Constraints(width, width, 0, Float.POSITIVE_INFINITY))).toList();
    }

    @Override
    public Rect sheetBounds() {
        return sheet;
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        int at = indexOf(picked);
        if (at < 0) return model.title();
        var row = lines.get(at).row();
        return model.title() + ", " + row.name() + (row.gain().isEmpty() ? "" : ", " + row.gain())
                + (row.price().isEmpty() ? "" : ", " + row.price()) + (row.note().isEmpty() ? "" : ", " + row.note());
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>();
        if (tabs != null) all.add(tabs);
        all.add(list);
        all.add(details);
        all.addAll(optionButtons);
        all.addAll(usual);
        if (main != null) all.add(main);
        all.add(search);
        all.add(close);
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        if (measured != ctx) {
            layout = new ElementLayout(ctx.measurer()).forNarrowPanels();
            measured = ctx;
            factWidth = -1;
        }
        sheet = SheetFrame.centred(bounds(), MAX_W, MAX_H);
        frame.place(sheet, tabs, true, ctx);
        frame.bar(model.title(), model.facts(), search, optionButtons, ctx);
        frame.foot(usual, null, main, ctx);
        Rect body = frame.body();
        summaryNodes = nodes(summary, body.width());
        float top = body.y();
        for (var node : summaryNodes) top += node.height() + LINE_GAP;
        float height = Math.max(0, body.bottom() - top);
        float listWidth = (float) Math.floor(body.width() * 0.47f);
        list.setBounds(new Rect(body.x(), top, listWidth, height), ctx);
        float x = body.x() + listWidth + GAP + 2;
        var place = new Rect(x, top, body.right() - x, height);
        if (factWidth != place.width()) {
            factWidth = place.width();
            factNodes = nodes(facts, place.width() - 10);
            float at = details.scroll();
            details.setBounds(place, ctx);
            details.setCount(factNodes.size());
            details.scrollTo(at);
        }
        details.setBounds(place, ctx);
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case UP, DOWN -> step(event.key() == Key.UP ? -1 : 1);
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

    private void step(int by) {
        for (int i = indexOf(picked) + by; i >= 0 && i < lines.size(); i += by) {
            if (lines.get(i).row() == null) continue;
            pick(lines.get(i).row().id());
            return;
        }
        if (by < 0) list.scrollTo(0);
    }

    /** Typing searches, wherever the focus is. */
    @Override
    public boolean onChar(int codePoint) {
        if (codePoint == ' ') return false;
        search.requestFocus();
        return codePoint == '/' || search.onChar(codePoint);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        var theme = ctx.theme();
        frame.paint(out, ctx);
        Rect body = frame.body();
        float y = body.y();
        for (var node : summaryNodes) {
            layout.paint(node, body.x(), y, theme, out);
            y += node.height() + LINE_GAP;
        }
        Rect box = list.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, box.x() - 1, box.y() - 1, box.width() + 2, box.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        for (Component child : children()) child.paint(out, ctx);
        if (lines.isEmpty()) {
            text(out, ctx, words.isEmpty() ? model.nothing(tab) : "No match", box.x() + 6, box.y() + 6, box.width() - 12,
                    TextStyle.BODY, ThemeTokens.TEXT_MUTED);
        }
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    private static float right(DrawList out, UiContext ctx, String text, float right, float y, TextStyle style, ColorRef color) {
        float width = ctx.measurer().width(text, style);
        out.text(text, right - width, y, style, ctx.theme().color(color), TextShadow.NONE);
        return width;
    }

    private final class ListRow extends Component {
        private final int index;

        ListRow(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return lines.get(index).row() == null ? Role.GROUP : Role.BUTTON;
        }

        @Override
        public String label() {
            var line = lines.get(index);
            return line.row() == null ? line.group() : line.row().name();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(ROW_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            var row = lines.get(index).row();
            if (row != null) pick(row.id());
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= lines.size()) return;
            Rect b = bounds();
            var line = lines.get(index);
            if (line.row() == null) {
                text(out, ctx, line.group(), b.x() + 5, b.y() + 4, b.width() - 10, TextStyle.CAPTION, ThemeTokens.ACCENT_TEXT);
                return;
            }
            var row = line.row();
            boolean now = row.id().equals(picked);
            boolean ready = row.state() != State.MISSING;
            Marks.row(out, ctx.theme(), b, now, isHovered());
            out.item(row.icon(), b.x() + 5, b.y() + (ROW_H - ICON) / 2, ICON, ready || now ? 1 : 0.6f);
            float x = b.x() + 5 + ICON + 5, right = b.right() - 4;
            float middle = b.y() + 8; // what stands alone on its side
            float gain = right(out, ctx, row.gain(), right, row.price().isEmpty() ? middle : b.y() + 3, TextStyle.MEDIUM, ready || now ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            float price = right(out, ctx, row.price(), right, row.gain().isEmpty() ? middle : b.y() + 13, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
            text(out, ctx, row.name(), x, row.note().isEmpty() ? middle : b.y() + 3, right - gain - 6 - x, TextStyle.BODY, ready || now ? row.color() : ThemeTokens.TEXT_MUTED);
            text(out, ctx, row.note(), x, b.y() + 13, right - price - 6 - x, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        }
    }

    private final class DetailLine extends Component {
        private final int index;

        DetailLine(int index) {
            this.index = index;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(12));
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index < factNodes.size()) layout.paint(factNodes.get(index), bounds().x(), bounds().y(), ctx.theme(), out);
        }
    }
}
