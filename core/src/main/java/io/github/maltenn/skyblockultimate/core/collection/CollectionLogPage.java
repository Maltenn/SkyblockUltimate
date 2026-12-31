package io.github.maltenn.skyblockultimate.core.collection;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Glide;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The collection log screen ({@code /sbu log}, docs/collection-log.md): a blocky sheet with the
 * log's tabs along the top, the tab's sources down the left with how full each is, and the chosen
 * source's slots as a grid of item icons (empty slots dimmed). Hovering a slot shows when it came,
 * at which kill count, and its drop rate. Typing searches every slot. Lives in core so it is tested
 * without the game; the platform screen only bridges input and painting.
 */
public final class CollectionLogPage extends Component implements CloseButton.Host {
    /** @param key what a click pins, or empty for a slot that cannot be pinned */
    public record Slot(String itemId, String name, long count, long firstMs, long firstKc, long lastKc, long oneIn,
            String key, boolean pinned) {
        public Slot(String itemId, String name, long count, long firstMs, long firstKc, long lastKc, long oneIn) {
            this(itemId, name, count, firstMs, firstKc, lastKc, oneIn, "", false);
        }

        public boolean obtained() {
            return count > 0;
        }
    }

    public record Source(String name, String kcLabel, long kc, List<Slot> slots) {
        public int filled() {
            return (int) slots.stream().filter(Slot::obtained).count();
        }
    }

    public record Tab(String name, List<Source> sources) {
        public int filled() {
            return sources.stream().mapToInt(Source::filled).sum();
        }

        public int size() {
            return sources.stream().mapToInt(s -> s.slots().size()).sum();
        }
    }

    public record Model(List<Tab> tabs, int filled, int size) {
        public static final Model EMPTY = new Model(List.of(), 0, 0);
    }

    /** Where the player was when the screen last closed. */
    public record Memory(int tab, int source) {}

    static final float MAX_W = 560;
    static final float MAX_H = 320;
    static final float PAD = SheetFrame.PAD;
    static final float LIST_W = 150;
    static final float WIDEST_LIST = 180;
    static final float ROW_H = 20;
    static final float CELL = 22;
    static final float GAP = 3;
    static final float HEADER_H = 30;

    private final Supplier<Model> model;
    private final TextField field = adopt(new TextField("Search", new TextEditState(32, c -> c >= ' '), this::typed)
            .hint("/").searchGlass());
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    private final TabRow tabs = adopt(new TabRow("Tab", List.of(), 0, this::openTab).noStop()
            .tints(i -> full(i) ? ThemeTokens.SUCCESS : null));
    private java.util.function.Consumer<String> pin = key -> {};
    private java.util.function.Function<String, List<String>> odds = key -> List.of();
    /** Of the slot below the pointer: worked out once, not every frame. */
    private String oddsKey = "";
    private List<String> oddsLines = List.of();
    private Model shown = Model.EMPTY;
    private int tab;
    private int source;
    private String query = "";
    private float listScroll;
    private float gridScroll;
    private float mouseX = -1;
    private float mouseY = -1;
    private Rect sheet = Rect.EMPTY;
    private final Entrance entrance = new Entrance();
    private final Entrance page = new Entrance();
    private boolean opened;
    private float listWidth = LIST_W;
    private double openedAt = Double.NaN;
    private double switchedAt = Double.NaN;
    private UiContext context;
    private float sheetFade = 1;
    /** What moves: the open source's bar, and both lists after a turn of the wheel. */
    private Mover sourceY;
    private final Glide listGlide = new Glide();
    private final Glide gridGlide = new Glide();
    /** The side the slots come in from: that of the tab or source they are behind. */
    private int side = -1;

    public CollectionLogPage(Supplier<Model> model, Memory memory) {
        this.model = model;
        if (memory != null) {
            tab = memory.tab();
            source = memory.source();
        }
        refresh();
    }

    /** Takes the key of a clicked slot; the next {@link #refresh} shows the pin. */
    public void onPin(java.util.function.Consumer<String> value) {
        pin = value;
    }

    /** What a slot's rate means for this player, by its key, for the tooltip. */
    public void odds(java.util.function.Function<String, List<String>> value) {
        odds = value;
        oddsKey = "";
    }

    private List<String> odds(String key) {
        if (!oddsKey.equals(key)) {
            oddsKey = key;
            oddsLines = key.isEmpty() ? List.of() : odds.apply(key);
        }
        return oddsLines;
    }

    public Memory memory() {
        return new Memory(tab, source);
    }

    /** Takes the latest log, keeping the place in it. */
    public void refresh() {
        Model next = model.get();
        shown = next == null ? Model.EMPTY : next;
        oddsKey = "";
        tab = Math.clamp(tab, 0, Math.max(0, shown.tabs().size() - 1));
        source = Math.clamp(source, 0, Math.max(0, sources().size() - 1));
        tabs.tabs(shown.tabs().stream().map(Tab::name).toList());
        showTab();
        relayout();
    }

    public Model model() {
        return shown;
    }

    public int tab() {
        return tab;
    }

    public int source() {
        return source;
    }

    public String query() {
        return query;
    }

    private List<Source> sources() {
        return shown.tabs().isEmpty() ? List.of() : shown.tabs().get(tab).sources();
    }

    /** The slots on the right: the chosen source's, or every match of the search. */
    public List<Slot> slots() {
        if (!query.isBlank()) {
            String q = query.strip().toLowerCase(Locale.ROOT);
            var found = new ArrayList<Slot>();
            for (Tab t : shown.tabs()) {
                for (Source s : t.sources()) {
                    for (Slot slot : s.slots()) {
                        if (slot.name().toLowerCase(Locale.ROOT).contains(q) || s.name().toLowerCase(Locale.ROOT).contains(q)) {
                            found.add(slot);
                        }
                    }
                }
            }
            return found;
        }
        var list = sources();
        return list.isEmpty() ? List.of() : list.get(source).slots();
    }

    /** The source a search result belongs to, for its tooltip. */
    private String sourceOf(Slot slot) {
        for (Tab t : shown.tabs()) {
            for (Source s : t.sources()) {
                if (s.slots().contains(slot)) return s.name();
            }
        }
        return "";
    }

    public void selectTab(int index) {
        if (index < 0 || index >= shown.tabs().size() || index == tab) return;
        side = index < tab ? -1 : 1;
        tab = index;
        source = 0;
        listScroll = 0;
        sourceY = null; // another list: its bar is where it is
        showTab();
        switched();
    }

    /** A click on a tab, also on the open one: the search's scroll goes with the search. */
    private void openTab(int index) {
        if (!query.isEmpty()) setQuery("");
        selectTab(index);
        requestFocus();
    }

    /** No tab is open while the search looks through all of them. */
    private void showTab() {
        tabs.show(query.isBlank() ? tab : -1);
    }

    private boolean full(int index) {
        Tab t = shown.tabs().get(index);
        return t.size() > 0 && t.filled() == t.size();
    }

    public void selectSource(int index) {
        if (index < 0 || index >= sources().size() || index == source) return;
        source = index;
        side = -1;
        // The keys go past what is in view: the list follows.
        showSource();
        switched();
    }

    public void setQuery(String value) {
        field.state().setText(value == null ? "" : value);
        typed(field.state().text());
    }

    private void typed(String text) {
        query = text;
        showTab();
        switched();
    }

    public TextField field() {
        return field;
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
    public List<Component> children() {
        return List.of(tabs, field, close);
    }

    private void switched() {
        gridScroll = 0;
        gridGlide.stop();
        listGlide.stop();
        switchedAt = context == null ? Double.NaN : context.clock().now();
        repaint();
    }

    @Override
    public Role role() {
        return Role.LIST; // the arrows choose in it; the search field and the close button are its own stops
    }

    @Override
    public String label() {
        var said = new StringBuilder("Collection log, ").append(shown.filled()).append(" of ").append(shown.size());
        if (!query.isBlank()) {
            said.append(". Search ").append(query.strip());
        } else if (!sources().isEmpty()) {
            Source chosen = sources().get(source);
            said.append(". ").append(shown.tabs().get(tab).name()).append(", ").append(chosen.name());
            if (chosen.kc() > 0) said.append(", ").append(chosen.kcLabel()).append(' ').append(chosen.kc());
        }
        List<Slot> slots = slots();
        said.append(". Found ").append(slots.stream().filter(slot -> slot.count() > 0).count()).append(" of ").append(slots.size());
        slots.stream().filter(slot -> slot.count() > 0).limit(8).forEach(slot -> said.append(", ").append(slot.name()));
        return said.toString();
    }

    @Override
    public boolean focusable() {
        return true;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        context = ctx;
        Rect b = bounds();
        sheet = SheetFrame.centred(b, MAX_W, MAX_H);
        frame.place(sheet, tabs, false, ctx);
        frame.bar("Collection log", total(), field, List.of(), ctx);
        // As wide as the longest name needs in this font, up to a point: the slots come first.
        float widest = LIST_W;
        for (Tab t : shown.tabs()) {
            for (Source s : t.sources()) {
                widest = Math.max(widest, textWidth(s.name(), TextStyle.BODY) + textWidth(count(s), TextStyle.CAPTION) + 16);
            }
        }
        listWidth = Math.round(Math.min(widest, Math.max(LIST_W, Math.min(WIDEST_LIST, sheet.width() * 0.36f))));
        // A larger window shows more, so there is less to scroll.
        listScroll = Math.min(listScroll, mostList());
        gridScroll = Math.min(gridScroll, mostGrid());
        if (!opened) showSource();
        opened = true;
    }

    private String total() {
        int pct = shown.size() == 0 ? 0 : Math.round(100f * shown.filled() / shown.size());
        return shown.filled() + "/" + shown.size() + " · " + pct + "%";
    }

    private static String count(Source source) {
        return source.filled() + "/" + source.slots().size();
    }

    /** Where {@code small} text starts so that it stands on the same line as {@code big} text at {@code y}. */
    private float level(float y, TextStyle big, TextStyle small) {
        return context == null ? y : y + context.measurer().baseline(big) - context.measurer().baseline(small);
    }

    private float mostList() {
        return Math.max(0, sources().size() * ROW_H - listRect().height());
    }

    private float mostGrid() {
        int rows = (slots().size() + columns() - 1) / columns();
        return Math.max(0, rows * (CELL + GAP) - gridRect().height());
    }

    /** Scrolls the list as far as the chosen source needs. */
    private void showSource() {
        float top = source * ROW_H;
        listScroll = Math.clamp(listScroll, Math.clamp(top + ROW_H - listRect().height(), 0, top), top);
        repaint();
    }

    // Areas of the sheet.

    private Rect listRect() {
        Rect body = frame.body();
        return new Rect(body.x(), body.y(), listWidth, body.height());
    }

    private Rect gridRect() {
        Rect list = listRect();
        float x = query.isBlank() ? list.right() + PAD : sheet.x() + PAD;
        return new Rect(x, list.y() + HEADER_H, sheet.right() - PAD - x, list.height() - HEADER_H);
    }

    private int columns() {
        return Math.max(1, (int) ((gridRect().width() + GAP) / (CELL + GAP)));
    }

    /** Where a slot stands now, for a picture of its tooltip. */
    public Rect slotBounds(int index) {
        return cellRect(index);
    }

    private Rect cellRect(int index) {
        Rect g = gridRect();
        int cols = columns();
        return new Rect(g.x() + (index % cols) * (CELL + GAP), g.y() + (index / cols) * (CELL + GAP) - gridScroll, CELL, CELL);
    }

    private float textWidth(String text, TextStyle style) {
        return context == null ? text.length() * 5 : context.measurer().width(text, style);
    }

    /** The slot under the pointer, or -1. */
    public int hoveredSlot() {
        Rect g = gridRect();
        if (!g.contains(mouseX, mouseY)) return -1;
        var list = slots();
        for (int i = 0; i < list.size(); i++) {
            if (cellRect(i).contains(mouseX, mouseY)) return i;
        }
        return -1;
    }

    // Input.

    @Override
    public void onHover(PointerEvent event) {
        mouseX = event.x();
        mouseY = event.y();
        repaint();
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        mouseX = event.x();
        mouseY = event.y();
        requestFocus();
        Rect list = listRect();
        if (query.isBlank() && list.contains(event.x(), event.y())) {
            selectSource((int) ((event.y() - list.y() + listScroll) / ROW_H));
            return true;
        }
        int slot = hoveredSlot();
        if (slot >= 0 && !slots().get(slot).key().isEmpty()) {
            pin.accept(slots().get(slot).key());
            repaint();
        }
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public boolean onScroll(float x, float y, float amount) {
        if (query.isBlank() && listRect().contains(x, y)) {
            float before = listScroll;
            listScroll = Math.clamp(listScroll - amount * ROW_H, 0, mostList());
            listGlide.moved(before - listScroll, listRect().height());
            repaint();
            return true;
        }
        if (gridRect().contains(x, y)) {
            float before = gridScroll;
            scrollGrid(-amount * (CELL + GAP));
            gridGlide.moved(before - gridScroll, gridRect().height());
            return true;
        }
        return false;
    }

    private void scrollGrid(float by) {
        gridScroll = Math.clamp(gridScroll + by, 0, mostGrid());
        repaint();
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case BACKSPACE -> {
                if (query.isEmpty()) return false;
                setQuery(query.substring(0, query.offsetByCodePoints(query.length(), -1)));
            }
            case ESCAPE -> {
                if (query.isEmpty()) return false;
                setQuery("");
                requestFocus();
            }
            case UP -> selectSource(source - 1);
            case DOWN -> selectSource(source + 1);
            case LEFT -> selectTab(tab - 1);
            case RIGHT -> selectTab(tab + 1);
            case PAGE_UP -> scrollGrid(-gridRect().height());
            case PAGE_DOWN -> scrollGrid(gridRect().height());
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean onChar(int codePoint) {
        if (Character.isISOControl(codePoint)) return false;
        field.requestFocus();
        // The slash only opens the field, as in the settings.
        return codePoint == '/' && query.isEmpty() || field.onChar(codePoint);
    }

    // Painting.

    @Override
    public void paint(DrawList out, UiContext ctx) {
        context = ctx;
        Theme theme = ctx.theme();
        if (sheet.width() <= 0 || sheet.height() <= 0) return;
        double now = ctx.clock().now();
        if (Double.isNaN(openedAt)) openedAt = now;
        float arrived = ctx.clock().reducedMotion() ? 1
                : (float) Math.min(1, (now - openedAt) / ctx.clock().style().ms(Motion.OPEN_MS));
        if (arrived < 1) repaint();
        entrance.open(out, ctx.clock().style(), arrived, Easing.EASE_OUT, Motion.SLIDE_PANEL, -1, sheet, Surfaces.pixel(theme));
        sheetFade = entrance.solid();
        out.fade(sheetFade);
        frame.paint(out, ctx);
        tabs.paint(out, ctx);
        field.paint(out, ctx);
        close.paint(out, ctx);
        if (query.isBlank()) list(out, ctx, theme);
        grid(out, ctx, theme, now);
        entrance.end(out, theme);
        out.fade(1);
        tooltip(out, ctx, theme);
    }

    private void list(DrawList out, UiContext ctx, Theme theme) {
        Rect l = listRect();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, l.x(), l.y(), l.width(), l.height(), Surfaces.round(theme, 2),
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        out.pushClip(l.x(), l.y(), l.width(), l.height());
        var list = sources();
        float left = listGlide.left(ctx.clock());
        if (left != 0) repaint();
        float scrolled = listScroll + Motion.px(left, Surfaces.pixel(theme));
        for (int i = 0; i < list.size(); i++) {
            float y = l.y() + i * ROW_H - scrolled;
            if (y + ROW_H < l.y() || y > l.bottom()) continue;
            Source s = list.get(i);
            boolean selected = i == source;
            boolean hover = new Rect(l.x(), y, l.width(), ROW_H).contains(mouseX, mouseY);
            if (selected || hover) {
                Surfaces.fill(out, theme, selected ? Surfaces.Kind.SELECTED : Surfaces.Kind.ROW_HOVER, l.x() + 1, y + 1,
                        l.width() - 2, ROW_H - 2, 0, theme.color(selected ? ThemeTokens.SURFACE_RAISED : ThemeTokens.SURFACE_HOVER));
            }
            int filled = s.filled();
            int size = s.slots().size();
            boolean full = size > 0 && filled == size;
            String count = count(s);
            float cw = textWidth(count, TextStyle.CAPTION);
            out.text(fit(s.name(), l.width() - cw - 16, TextStyle.BODY), l.x() + 6, y + 4, TextStyle.BODY,
                    theme.color(full ? ThemeTokens.SUCCESS : ThemeTokens.TEXT), TextShadow.NONE);
            out.text(count, l.right() - 5 - cw, level(y + 4, TextStyle.BODY, TextStyle.CAPTION), TextStyle.CAPTION,
                    theme.color(full ? ThemeTokens.SUCCESS : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            float track = l.width() - 12;
            out.fillRect(l.x() + 6, y + ROW_H - 4, track, 1, 0, theme.color(ThemeTokens.DIVIDER));
            if (size > 0) {
                out.fillRect(l.x() + 6, y + ROW_H - 4, track * filled / size, 1, 0,
                        theme.color(full ? ThemeTokens.SUCCESS : ThemeTokens.ACCENT));
            }
        }
        if (source < list.size()) {
            float at = source * ROW_H;
            if (sourceY == null) sourceY = new Mover(ctx.clock(), at);
            sourceY.to(at, Motion.SWITCH_MS, Motion.SOFT);
            if (sourceY.moving()) repaint();
            out.fillRect(l.x() + 1, l.y() + 1 + Motion.px(sourceY.value(), Surfaces.pixel(theme)) - scrolled, 2, ROW_H - 2, 0,
                    theme.color(ThemeTokens.ACCENT));
        }
        out.popClip();
    }

    private void grid(DrawList out, UiContext ctx, Theme theme, double now) {
        Rect g = gridRect();
        float hy = g.y() - HEADER_H + 2;
        var slots = slots();
        if (query.isBlank() && !sources().isEmpty()) {
            Source s = sources().get(source);
            out.text(s.name(), g.x(), hy, TextStyle.CARD_TITLE, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            String right = s.kcLabel().isEmpty() ? "" : s.kcLabel() + " " + number(s.kc());
            if (!right.isEmpty()) {
                out.text(right, g.right() - textWidth(right, TextStyle.CAPTION), level(hy, TextStyle.CARD_TITLE, TextStyle.CAPTION),
                        TextStyle.CAPTION,
                        theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            }
            int filled = s.filled();
            boolean full = filled == s.slots().size() && filled > 0;
            out.fillRect(g.x(), hy + 15, g.width(), 2, 0, theme.color(ThemeTokens.SURFACE_SUNKEN));
            if (!s.slots().isEmpty()) {
                out.fillRect(g.x(), hy + 15, g.width() * filled / s.slots().size(), 2, 0,
                        theme.color(full ? ThemeTokens.SUCCESS : ThemeTokens.ACCENT));
            }
        } else if (!query.isBlank()) {
            out.text(slots.size() + (slots.size() == 1 ? " match" : " matches"), g.x(), hy, TextStyle.CARD_TITLE,
                    theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        }
        if (shown.tabs().isEmpty()) {
            out.text("No log on this profile yet", g.x(), g.y() + 4, TextStyle.BODY, theme.color(ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            return;
        }
        out.pushClip(g.x() - 1, g.y() - 1, g.width() + 2, g.height() + 2);
        double since = Double.isNaN(switchedAt) ? Double.POSITIVE_INFINITY : now - switchedAt;
        int hovered = hoveredSlot();
        float left = gridGlide.left(ctx.clock());
        if (left != 0) repaint();
        boolean pixel = Surfaces.pixel(theme);
        MotionStyle style = ctx.clock().style();
        boolean turning = style == MotionStyle.PAGE && !ctx.clock().reducedMotion() && since < style.ms(Motion.PAGE_MS);
        if (turning) {
            repaint();
            page.page(out, style, (float) (since / style.ms(Motion.PAGE_MS)), Easing.EASE_OUT, 0, side, g, pixel);
        }
        for (int i = 0; i < slots.size(); i++) {
            // Cells assemble one after another after a switch, as the settings rows do.
            float t = ctx.clock().reducedMotion() || style == MotionStyle.PAGE ? 1 : style.part(since, i);
            float in = style.way(t);
            Rect rest = cellRect(i);
            Rect c = t >= 1 && left == 0 ? rest
                    : new Rect(rest.x() + Motion.px(style.x(in, Motion.SLIDE_MENU, side), pixel),
                    rest.y() - Motion.px(left - style.y(in, Motion.SLIDE_MENU, 0), pixel), rest.width(), rest.height());
            if (c.bottom() < g.y() || c.y() > g.bottom()) continue;
            Slot slot = slots.get(i);
            if (t < 1) repaint();
            float base = out.fade(sheetFade * style.solid(t, Easing.EASE_OUT));
            int well = theme.color(ThemeTokens.SURFACE_SUNKEN);
            Surfaces.fill(out, theme, i == hovered ? Surfaces.Kind.SLOT_HOVER : Surfaces.Kind.SUNKEN, c.x(), c.y(), c.width(),
                    c.height(), Surfaces.round(theme, 2), well);
            out.item(slot.itemId(), c.x() + 3, c.y() + 3, 16);
            if (!slot.obtained()) {
                // An icon cannot fade, so an empty slot is the icon under a dark veil, as in a collection log.
                out.fillRect(c.x() + 1, c.y() + 1, c.width() - 2, c.height() - 2, 0, (well & 0x00FFFFFF) | 0xB4000000);
            }
            if (slot.pinned()) out.strokeRect(c.x(), c.y(), c.width(), c.height(), 1, 0, theme.color(ThemeTokens.ACCENT));
            if (slot.count() > 1) {
                String n = slot.count() > 999 ? "999+" : Long.toString(slot.count());
                out.text(n, c.right() - 1 - textWidth(n, TextStyle.CAPTION), c.bottom() - 8, TextStyle.CAPTION,
                        theme.color(ThemeTokens.TEXT), TextShadow.OUTLINE);
            }
            out.fade(base);
        }
        if (turning) {
            page.end(out, theme);
        }
        out.popClip();
    }

    private void tooltip(DrawList out, UiContext ctx, Theme theme) {
        int index = hoveredSlot();
        if (index < 0) {
            oddsKey = "";
            return;
        }
        Slot slot = slots().get(index);
        var lines = new ArrayList<String>();
        if (!query.isBlank()) lines.add(sourceOf(slot));
        if (slot.obtained()) {
            lines.add("Obtained ×" + number(slot.count()));
            String date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ROOT)
                    .format(Instant.ofEpochMilli(slot.firstMs()).atZone(ZoneId.systemDefault()));
            lines.add("First " + date + (slot.firstKc() > 0 ? " at " + number(slot.firstKc()) : ""));
            if (slot.count() > 1 && slot.firstKc() > 0 && slot.lastKc() > 0) lines.add("Last at " + number(slot.lastKc()));
        } else {
            lines.add("Not obtained yet");
        }
        if (slot.oneIn() > 0) {
            String rate = "1 in " + number(slot.oneIn());
            if (slot.obtained() && slot.firstKc() > 0) {
                rate += slot.firstKc() <= slot.oneIn() ? " · lucky" : " · dry ×" + String.format(Locale.ROOT, "%.1f",
                        (double) slot.firstKc() / slot.oneIn());
            }
            lines.add(rate);
        }
        lines.addAll(odds(slot.key()));
        if (!slot.key().isEmpty()) lines.add(slot.pinned() ? "Click to unpin" : "Click to pin to your HUD");
        float w = textWidth(slot.name(), TextStyle.MEDIUM);
        for (String line : lines) w = Math.max(w, textWidth(line, TextStyle.CAPTION));
        w += 12;
        float h = 19 + lines.size() * 10;
        Rect c = cellRect(index);
        float x = c.right() + 4 + w > bounds().right() ? c.x() - 4 - w : c.right() + 4;
        float y = Math.min(c.y(), bounds().bottom() - h - 2);
        Surfaces.floating(out, theme, Surfaces.Kind.TOOLTIP, x, y, w, h, Surfaces.round(theme, 3),
                theme.color(ThemeTokens.SURFACE_RAISED));
        out.text(slot.name(), x + 6, y + 5, TextStyle.MEDIUM,
                theme.color(slot.obtained() ? ThemeTokens.ACCENT_TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        for (int i = 0; i < lines.size(); i++) {
            out.text(lines.get(i), x + 6, y + 17 + i * 10, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY),
                    TextShadow.NONE);
        }
    }

    private String fit(String text, float width, TextStyle style) {
        if (textWidth(text, style) <= width) return text;
        String cut = text;
        while (cut.length() > 1 && textWidth(cut + "…", style) > width) cut = cut.substring(0, cut.length() - 1);
        return cut + "…";
    }

    static String number(long n) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(n);
    }
}
