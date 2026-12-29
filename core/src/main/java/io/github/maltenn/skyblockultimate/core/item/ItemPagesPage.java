package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemPages.Item;
import io.github.maltenn.skyblockultimate.api.item.ItemPages.Page;
import io.github.maltenn.skyblockultimate.api.item.ItemPages.Row;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * Many pages of items at once ({@link ItemPages}): their grids side by side in one scrolling sheet, places
 * without a grid as short lists of the same width, a search box and a button for another view. The places are worked out when the pages or the window change,
 * and only pages in view are drawn. A press on a page, or Enter, hands its slot to the {@link Source},
 * which decides what that does.
 */
public final class ItemPagesPage extends Component implements CloseButton.Host {
    /** Who the pages come from. */
    public interface Source {
        /** A press on a page or on the button. */
        void press(int slot);

        void search(String words);

        Optional<ItemTip> tip(int page, int place);
    }

    static final int COLUMNS = 9;
    static final float PAD = 6, HEAD = SheetFrame.BAR + 5, GAP = 6, TITLE = 12, GUTTER = 6;
    /** Slots as large as the game's, or without a gap where that fits one more page beside the others. */
    static final float CELL = 18, SMALL_CELL = 16;
    /** A line of a list: the name over where it is. */
    static final float ROW = 22;
    /** A lower window keeps the room of the tabs for the pages. */
    private static final float TABS_FROM = 300;
    private static final int MOST_TABS = 6;
    private static final String ALL = "All";
    /** Room under the header for the line that says why there is no page. */
    static final float EMPTY = 20;
    /** Pages drawn on one layer of the game's. */
    private static final int BATCH = 3;
    private static final double GLIDE_MS = 45;
    /** The second press of a double click that opened this screen comes this soon, and is meant for the last one. */
    static final double SETTLE_MS = 250;
    private static final int VEIL = 0xC0000000;

    private final Source source;
    private final TextField field;
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    /** One for each kind of place whose pages are numbered, such as every Ender Chest page. */
    private final TabRow tabs = adopt(new TabRow("Places", List.of(ALL), 0, this::openTab).noStop());
    private ItemPages all;
    private String kind = ALL;
    private float head = HEAD;
    private ItemPages shown;
    private Button other;
    private Rect sheet = Rect.EMPTY;
    private Rect view = Rect.EMPTY;
    private float cell = CELL;
    private int across = 1;
    /** Each page's place in the content, by index, and which line of pages it is in. */
    private Rect[] places = {};
    private int[] lines = {};
    private float content;
    /**
     * The most pages and the tallest content so far: the search box stays where it is while words are
     * typed, and only the lower edge follows what was found.
     */
    private int most;
    private float tallest;

    private float scroll;
    private float drawn;
    private double drawnAt = Double.NaN;
    private double openedAt = Double.NaN;
    private boolean dragging;
    private float dragFrom;
    private float dragScroll;

    private float mouseX = Float.NaN;
    private float mouseY = Float.NaN;
    /** The keys were used last, so their place counts and not the pointer's. */
    private boolean keys;
    private int page = -1;
    private int place;
    private Spot active;
    private Optional<ItemTip> tip = Optional.empty();
    private UiContext context;

    /** A page by index and one of its slots, -1 for its title line. */
    private record Spot(int page, int place) {}

    public ItemPagesPage(Source source, ItemPages pages, String words) {
        this.source = source;
        field = adopt(new TextField("Search", new TextEditState(), this::typed)).searchGlass();
        field.state().setText(words);
        take(pages);
    }

    /** Shows newer pages and stays where it is. */
    public void show(ItemPages pages) {
        int slot = page < 0 || page >= shown.pages().size() ? -1 : shown.pages().get(page).slot();
        take(pages);
        page = -1;
        for (int i = 0; i < pages.pages().size() && slot >= 0; i++) if (pages.pages().get(i).slot() == slot) page = i;
        if (page >= 0 && place >= pages.pages().get(page).size()) place = 0;
        active = null;
        tip = Optional.empty();
        relayout();
    }

    private void take(ItemPages pages) {
        if (shown == null || !shown.other().equals(pages.other())) {
            boolean focused = other != null && other.isFocused();
            other = pages.other().map(action -> adopt(new Button(action.label(), () -> source.press(action.slot())))).orElse(null);
            if (focused) field.requestFocus();
        }
        boolean anew = all == null || !all.title().equals(pages.title()) || !all.other().equals(pages.other());
        all = pages;
        var kinds = new LinkedHashSet<>(anew ? List.of(ALL) : tabs.tabs());
        pages.pages().forEach(each -> kinds.add(kindOf(each)));
        if (!kinds.contains(kind)) kind = ALL;
        tabs.tabs(List.copyOf(kinds));
        tabs.show(tabs.tabs().indexOf(kind));
        filter();
    }

    /** What a page is without its number. */
    private static String kindOf(Page page) {
        return page.title().replaceFirst(" #?\\d+$", "");
    }

    private void filter() {
        shown = kind.equals(ALL) ? all : new ItemPages(all.title(), all.summary(), all.empty(),
                all.pages().stream().filter(each -> kindOf(each).equals(kind)).toList(), all.other());
    }

    private void openTab(int index) {
        kind = tabs.tabs().get(index);
        filter();
        page = -1;
        active = null;
        tip = Optional.empty();
        scroll = drawn = 0;
        requestFocus();
        relayout();
    }

    /** Tabs say something only where pages of one kind are many and the kinds are few. */
    private boolean tabbed(float height) {
        int kinds = tabs.tabs().size() - 1;
        return height >= TABS_FROM && kinds >= 2 && kinds <= MOST_TABS && all.pages().stream().anyMatch(each -> !kindOf(each).equals(each.title()));
    }

    private void typed(String words) {
        page = -1;
        scroll = drawn = 0;
        source.search(words);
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

    public ItemPages pages() {
        return shown;
    }

    // ---- places ---------------------------------------------------------------------------------

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    private static int across(float width, float cell) {
        return (int) ((width + GAP) / (COLUMNS * cell + GAP));
    }

    @Override
    protected void arrange(UiContext ctx) {
        context = ctx;
        Rect b = bounds();
        float margin = b.width() < 640 ? 4 : 10;
        boolean row = tabbed(b.height()) || !kind.equals(ALL);
        head = HEAD + (row ? SheetFrame.TABS : 0);
        float widest = b.width() - 2 * margin - 2 * PAD - GUTTER;
        most = Math.max(most, shown.pages().size());
        float size = across(widest, CELL) < 3 && across(widest, SMALL_CELL) > across(widest, CELL) ? SMALL_CELL : CELL;
        // Never so narrow that the title line has no room.
        int columns = Math.clamp(across(widest, size), 1, Math.max(3, most));
        if (size != cell || columns != across) tallest = 0; // another window: what stood in the last one says nothing
        cell = size;
        across = columns;
        place();
        tallest = Math.max(tallest, content);
        float w = across * (COLUMNS * cell + GAP) - GAP + 2 * PAD + GUTTER;
        float room = b.height() - 2 * margin;
        float full = Math.min(room, head + tallest + PAD);
        float h = Math.min(room, head + content + PAD);
        sheet = new Rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - full) / 2), w, Math.round(h));
        view = Rect.between(sheet.x() + PAD, sheet.y() + head, sheet.right() - PAD - GUTTER, sheet.bottom() - PAD);
        frame.place(sheet, row ? tabs : null, false, ctx);
        if (!row) tabs.setBounds(Rect.EMPTY, ctx);
        frame.bar(shown.title(), shown.summary(), field, other == null ? List.of() : List.of(other), ctx);
        scrollTo(scroll);
        drawn = Math.clamp(drawn, 0, most());
        if (page >= 0 && keys) reveal(); // after the wheel or the pointer the sheet stays where it is
    }

    private void place() {
        var pages = shown.pages();
        places = new Rect[pages.size()];
        lines = new int[pages.size()];
        float top = 0, height = 0;
        int column = 0, line = 0;
        for (int i = 0; i < places.length; i++) {
            // Lists, grids and the title lines of unknown pages each stand in lines of their own.
            if (column == across || column > 0 && kind(pages.get(i)) != kind(pages.get(i - 1))) {
                column = 0;
                line++;
                top += height + GAP;
                height = 0;
            }
            float h = TITLE + rows(pages.get(i)) * high(pages.get(i));
            places[i] = new Rect(column++ * (COLUMNS * cell + GAP), top, COLUMNS * cell, h);
            lines[i] = line;
            height = Math.max(height, h);
        }
        content = places.length == 0 ? EMPTY : top + height;
    }

    private static boolean list(Page page) {
        return !page.rows().isEmpty();
    }

    private static int kind(Page page) {
        return page.size() == 0 ? 0 : list(page) ? 1 : 2;
    }

    private static int columns(Page page) {
        return list(page) ? 1 : COLUMNS;
    }

    private static int rows(Page page) {
        return (page.size() + columns(page) - 1) / columns(page);
    }

    private float wide(Page page) {
        return list(page) ? COLUMNS * cell : cell;
    }

    private float high(Page page) {
        return list(page) ? ROW : cell;
    }

    Rect sheet() {
        return sheet;
    }

    /** Where a page is on the screen now. It may be out of view. */
    public Rect pageRect(int index) {
        Rect r = places[index];
        return new Rect(view.x() + r.x(), view.y() + r.y() - Math.round(drawn), r.width(), r.height());
    }

    private Rect cellRect(Spot spot) {
        Rect at = pageRect(spot.page);
        if (spot.place < 0) return new Rect(at.x(), at.y(), at.width(), TITLE);
        Page page = shown.pages().get(spot.page);
        float w = wide(page), h = high(page);
        return new Rect(at.x() + spot.place % columns(page) * w, at.y() + TITLE + spot.place / columns(page) * h, w, h);
    }

    private Spot spotAt(float x, float y) {
        if (dragging || !view.contains(x, y)) return null;
        for (int i = 0; i < places.length; i++) {
            Rect at = pageRect(i);
            if (!at.contains(x, y)) continue;
            if (y < at.y() + TITLE) return new Spot(i, -1);
            Page page = shown.pages().get(i);
            int column = Math.min(columns(page) - 1, (int) ((x - at.x()) / wide(page)));
            return new Spot(i, (int) ((y - at.y() - TITLE) / high(page)) * columns(page) + column);
        }
        return null;
    }

    /** What is pointed at, by the pointer or the keys. */
    private Spot spot() {
        if (keys) return page < 0 || !isFocused() ? null : new Spot(page, shown.pages().get(page).size() == 0 ? -1 : place);
        // Over the search box or the button the last place on the sheet counts no longer.
        return isHovered() ? spotAt(mouseX, mouseY) : null;
    }

    /** Looks again at what is pointed at, and says whether that changed. */
    private boolean point() {
        Spot now = spot();
        if (now == null ? active == null : now.equals(active)) return false;
        active = now;
        tip = now == null || now.place < 0 || row(now).isEmpty() && item(now).isEmpty() ? Optional.empty()
                : source.tip(shown.pages().get(now.page).slot(), now.place);
        return true;
    }

    private Optional<Item> item(Spot spot) {
        return shown.pages().get(spot.page).items().stream().filter(item -> item.place() == spot.place).findFirst();
    }

    /** The line of a list that is meant; empty on its title and on a page of slots. */
    private Optional<Row> row(Spot spot) {
        var rows = shown.pages().get(spot.page).rows();
        return spot.place < 0 || spot.place >= rows.size() ? Optional.empty() : Optional.of(rows.get(spot.place));
    }

    /** The tooltip to draw, if an item is pointed at. */
    public Optional<ItemTip> tip() {
        return tip;
    }

    /** What a press does there, for the line under the tooltip. */
    public String hint() {
        if (active == null) return "";
        Page at = shown.pages().get(active.page);
        var row = row(active);
        if (row.isPresent()) return row.get().opens() ? (keys ? "Enter" : "Click") + " · " + row.get().press() : at.closed();
        return at.opens() ? (keys ? "Enter" : "Click") + " · Open " + at.title() : at.closed();
    }

    /** Where the keys point, for the tooltip; empty while the pointer does. */
    public Optional<Rect> keyRect() {
        return keys && active != null ? Optional.of(cellRect(active)) : Optional.empty();
    }

    // ---- scrolling ------------------------------------------------------------------------------

    private float most() {
        return Math.max(0, content - view.height());
    }

    private void scrollTo(float value) {
        scroll = Math.clamp(value, 0, most());
        repaint();
    }

    public float scroll() {
        return scroll;
    }

    /** The least way that shows the page the keys are on, or the line of a list, which can be longer than the view. */
    private void reveal() {
        Rect r = places[page];
        if (list(shown.pages().get(page))) {
            r = new Rect(r.x(), r.y() + (place <= 0 ? 0 : TITLE + place * ROW), r.width(), place <= 0 ? TITLE + ROW : ROW);
        }
        if (r.y() < scroll) scrollTo(r.y());
        else if (r.bottom() > scroll + view.height()) scrollTo(Math.min(r.y(), r.bottom() - view.height()));
    }

    /** Glides towards {@link #scroll}. */
    private void glide(UiContext ctx) {
        double now = ctx.clock().now();
        double passed = Double.isNaN(drawnAt) ? 0 : now - drawnAt;
        drawnAt = now;
        float left = scroll - drawn;
        if (Math.abs(left) < 0.5f || dragging || ctx.clock().reducedMotion()) drawn = scroll;
        else drawn += left * (float) (1 - Math.exp(-Math.min(passed, 50) / GLIDE_MS));
        if (drawn != scroll) repaint();
        else drawnAt = Double.NaN;
    }

    private Rect thumb() {
        float length = Math.max(16, view.height() * view.height() / content);
        float y = view.y() + (view.height() - length) * (most() == 0 ? 0 : drawn / most());
        return new Rect(sheet.right() - PAD - 3, y, 3, length);
    }

    private boolean overThumb(float x, float y) {
        return most() > 0 && x >= view.right() + 1 && x < sheet.right() && y >= view.y() && y < view.bottom();
    }

    @Override
    public boolean onScroll(float x, float y, float amount) {
        keys = false;
        scrollTo(scroll - amount * 40);
        return true;
    }

    // ---- input ----------------------------------------------------------------------------------

    @Override
    public void onHover(PointerEvent event) {
        if (event.x() == mouseX && event.y() == mouseY) return;
        mouseX = event.x();
        mouseY = event.y();
        keys = false;
        if (point()) repaint();
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        mouseX = event.x();
        mouseY = event.y();
        keys = false;
        if (event.button() != PointerEvent.LEFT) return true;
        if (overThumb(event.x(), event.y())) {
            Rect thumb = thumb();
            if (event.y() < thumb.y() || event.y() >= thumb.bottom()) {
                scrollTo((event.y() - view.y() - thumb.height() / 2) / Math.max(1, view.height() - thumb.height()) * most());
            }
            dragging = true;
            dragFrom = event.y();
            dragScroll = scroll;
            return true;
        }
        Spot spot = spotAt(event.x(), event.y());
        if (spot != null && settled()) press(spot);
        return true;
    }

    @Override
    public void onPointerDrag(PointerEvent event) {
        mouseX = event.x();
        mouseY = event.y();
        if (dragging) scrollTo(dragScroll + (event.y() - dragFrom) * most() / Math.max(1, view.height() - thumb().height()));
    }

    @Override
    public void onPointerUp(PointerEvent event) {
        dragging = false;
        repaint();
    }

    private boolean settled() {
        return context != null && context.clock().now() - openedAt >= SETTLE_MS;
    }

    private void press(Spot spot) {
        Page at = shown.pages().get(spot.page);
        var row = row(spot);
        if (row.isPresent() ? !row.get().opens() : !at.opens()) return;
        sound(UiSound.CLICK);
        source.press(row.map(Row::slot).orElse(at.slot()));
    }

    /** Tab goes from the cross and the button to the search box to one page after another; arrows go over the slots. */
    @Override
    public boolean onKey(KeyEvent event) {
        if (uiRoot() != null) uiRoot().layout(); // another key may have changed the pages in this same frame
        boolean box = field.isFocused();
        if (event.key() == Key.F && event.ctrl()) {
            field.requestFocus();
        } else if (event.key() == Key.PAGE_UP || event.key() == Key.PAGE_DOWN) {
            keys = false;
            scrollTo(scroll + (event.key() == Key.PAGE_UP ? -1 : 1) * view.height() * 0.9f);
        } else if (close.isFocused()) {
            if (event.key() != Key.TAB && event.key() != Key.DOWN) return false;
            if (!event.shift()) (other != null ? other : field).requestFocus();
        } else if (other != null && other.isFocused()) {
            if (event.key() != Key.TAB && event.key() != Key.DOWN) return false;
            (event.key() == Key.TAB && event.shift() ? close : field).requestFocus();
        } else if (box && event.key() == Key.TAB && event.shift()) {
            (other != null ? other : close).requestFocus();
        } else if (box) {
            if (event.key() != Key.TAB && event.key() != Key.DOWN && event.key() != Key.ENTER) return false;
            enter();
        } else {
            switch (event.key()) {
                case LEFT -> move(-1, 0);
                case RIGHT -> move(1, 0);
                case UP -> move(0, -1);
                case DOWN -> move(0, 1);
                case HOME -> go(0);
                case END -> go(places.length - 1);
                case TAB -> {
                    int next = page < 0 ? firstInView() : page + (event.shift() ? -1 : 1);
                    if (next < 0) field.requestFocus();
                    else go(next < places.length ? next : 0);
                }
                case ENTER -> {
                    if (keys && page >= 0) press(new Spot(page, place));
                }
                case BACKSPACE -> {
                    field.requestFocus();
                    return field.onKey(event);
                }
                default -> {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public boolean onChar(int codePoint) {
        if (Character.isISOControl(codePoint) || Character.isWhitespace(codePoint)) return false;
        field.requestFocus();
        return field.onChar(codePoint);
    }

    private void enter() {
        if (places.length == 0) return;
        requestFocus();
        go(page < 0 ? firstInView() : page);
    }

    private int firstInView() {
        for (int i = 0; i < places.length; i++) if (places[i].y() >= scroll - 1) return i;
        return places.length - 1;
    }

    /** To a page: its first match, else its first slot. */
    private void go(int index) {
        if (index < 0 || index >= places.length) return;
        page = index;
        place = shown.pages().get(index).found().flatMap(found -> found.stream().min(Integer::compare)).orElse(0);
        arrived();
    }

    private void arrived() {
        keys = true;
        reveal();
        point();
        repaint();
    }

    /** One slot further, over the edge into the page there. */
    private void move(int dx, int dy) {
        if (page < 0 || !keys) {
            go(page < 0 ? firstInView() : page);
            return;
        }
        Page at = shown.pages().get(page);
        int columns = columns(at), rows = rows(at), column = Math.max(0, place) % columns + dx;
        int row = place < 0 ? -1 + dy : place / columns + dy;
        // The title of a list does something of its own: for all of its lines.
        int top = list(at) && at.opens() ? -1 : 0;
        if (rows > 0 && column >= 0 && column < columns && row >= top && row < rows) {
            place = row < 0 ? -1 : row * columns + column;
        } else if (dx != 0) {
            int next = page + dx;
            if (next < 0 || next >= places.length) return;
            enter(next, Math.max(0, row), dx > 0 ? 0 : COLUMNS - 1);
        } else {
            int next = beside(dy);
            if (next < 0) {
                if (dy < 0) field.requestFocus();
                return;
            }
            enter(next, dy > 0 ? 0 : Integer.MAX_VALUE, column);
        }
        arrived();
    }

    /** Into another page, at the slot or line nearest to that row and column. */
    private void enter(int index, int row, int column) {
        page = index;
        Page at = shown.pages().get(index);
        place = Math.clamp(row, 0, Math.max(0, rows(at) - 1)) * columns(at) + Math.min(column, columns(at) - 1);
    }

    /** The page in the line above or below, in the same column or the last one there; -1 for none. */
    private int beside(int dy) {
        int found = -1;
        for (int i = 0; i < places.length; i++) {
            if (lines[i] == lines[page] + dy && places[i].x() <= places[page].x()) found = i;
        }
        return found;
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void paint(DrawList out, UiContext ctx) {
        context = ctx;
        if (Double.isNaN(openedAt)) openedAt = ctx.clock().now();
        Theme theme = ctx.theme();
        glide(ctx);
        point();
        frame.paint(out, ctx);
        if (tabs.bounds().height() > 0) tabs.paint(out, ctx);
        field.paint(out, ctx);
        close.paint(out, ctx);
        if (other != null) other.paint(out, ctx);
        if (places.length == 0) {
            float w = ctx.measurer().width(shown.empty(), TextStyle.BODY);
            text(out, shown.empty(), Math.round(view.centerX() - w / 2), view.y() + 6, w + 1, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            return;
        }
        out.pushClip(view.x() - 1, view.y(), view.width() + 2, view.height());
        int first = 0, end = places.length;
        while (first < end && pageRect(first).bottom() <= view.y()) first++;
        while (end > first && pageRect(end - 1).y() >= view.bottom()) end--;
        for (int i = first; i < end; i += BATCH) {
            if (i > first) out.layer();
            pages(out, theme, i, Math.min(end, i + BATCH));
        }
        if (keys && active != null) {
            Rect ring = cellRect(active);
            Marks.focusRingInside(out, theme, ring.x(), ring.y(), ring.width(), ring.height(), 0);
        }
        out.popClip();
        if (most() > 0) {
            Rect thumb = thumb();
            boolean hot = dragging || overThumb(mouseX, mouseY);
            out.fillRect(thumb.x(), thumb.y(), thumb.width(), thumb.height(), 0,
                    theme.color(hot ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED));
        }
    }

    /** One kind after the other: in turns, icons, veils and numbers would need a layer each for the game. */
    private void pages(DrawList out, Theme theme, int first, int end) {
        for (int i = first; i < end; i++) well(out, theme, i, pageRect(i));
        for (int i = first; i < end; i++) items(out, theme, i, pageRect(i), Part.ICON);
        for (int i = first; i < end; i++) items(out, theme, i, pageRect(i), Part.VEIL);
        for (int i = first; i < end; i++) {
            items(out, theme, i, pageRect(i), Part.COUNT);
            title(out, i, pageRect(i));
        }
    }

    private enum Part { ICON, VEIL, COUNT }

    private boolean lit(int index) {
        return active != null && active.page == index;
    }

    /** What lies under the items: one well with lines over it, not 45 wells. */
    private void well(DrawList out, Theme theme, int index, Rect at) {
        if (lit(index) && (active.place < 0 || !list(shown.pages().get(index)))) {
            out.fillRect(at.x(), at.y(), at.width(), TITLE, 0, theme.color(ThemeTokens.SURFACE_HOVER));
        }
        int rows = rows(shown.pages().get(index));
        int line = theme.color(ThemeTokens.DIVIDER);
        if (rows == 0) {
            out.fillRect(at.x(), at.bottom() - 1, at.width(), 1, 0, line);
            return;
        }
        float top = at.y() + TITLE;
        Page p = shown.pages().get(index);
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, at.x(), top, at.width(), rows * high(p), 0,
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        if (list(p)) {
            for (int r = Math.max(1, firstRow(at)); r < endRow(at, rows); r++) {
                out.fillRect(at.x(), top + r * ROW, at.width(), 1, 0, line);
            }
            if (lit(index) && active.place >= 0) {
                Rect hot = cellRect(active);
                out.fillRect(hot.x(), hot.y(), hot.width(), hot.height(), 0, theme.color(ThemeTokens.SURFACE_HOVER));
            }
            return;
        }
        for (int c = 1; c < COLUMNS; c++) out.fillRect(at.x() + c * cell, top, 1, rows * cell, 0, line);
        for (int r = 1; r < rows; r++) out.fillRect(at.x(), top + r * cell, at.width(), 1, 0, line);
        if (lit(index) && active.place >= 0) {
            Rect hot = cellRect(active);
            out.fillRect(hot.x(), hot.y(), cell, cell, 0, theme.color(ThemeTokens.SLOT_HOVER));
        }
    }

    /** The first line of a list in view, and the one after the last. */
    private int firstRow(Rect at) {
        return Math.max(0, (int) ((view.y() - at.y() - TITLE) / ROW));
    }

    private int endRow(Rect at, int rows) {
        return Math.clamp((int) Math.ceil((view.bottom() - at.y() - TITLE) / ROW), 0, rows);
    }

    private void rows(DrawList out, Page p, Rect at, Part part) {
        if (part == Part.VEIL) return;
        for (int i = firstRow(at); i < endRow(at, p.rows().size()); i++) {
            Row row = p.rows().get(i);
            float y = at.y() + TITLE + i * ROW;
            if (part == Part.ICON) {
                if (!row.icon().isEmpty()) out.item(row.icon(), at.x() + 3, y + 3, 16);
                continue;
            }
            float x = at.x() + (row.icon().isEmpty() ? 4 : 21), right = at.right() - 3;
            float count = context.measurer().width(row.count(), TextStyle.BODY);
            text(out, row.name(), x, y + 2, right - x - (count > 0 ? count + 4 : 0), TextStyle.BODY, ThemeTokens.TEXT);
            text(out, row.count(), right - count, y + 2, count + 1, TextStyle.BODY, ThemeTokens.TEXT);
            float age = context.measurer().width(row.age(), TextStyle.CAPTION);
            text(out, row.where(), x, y + 11, right - x - (age > 0 ? age + 4 : 0), TextStyle.CAPTION, ThemeTokens.TEXT_SECONDARY);
            text(out, row.age(), right - age, y + 11, age + 1, TextStyle.CAPTION,
                    row.tone() == Tone.NEUTRAL ? ThemeTokens.TEXT_MUTED : row.tone().text());
        }
    }

    private void items(DrawList out, Theme theme, int index, Rect at, Part part) {
        Page p = shown.pages().get(index);
        if (list(p)) {
            rows(out, p, at, part);
            return;
        }
        var found = p.found().orElse(null);
        if (part == Part.VEIL && found == null) return;
        float inset = (cell - 16) / 2;
        // An icon cannot fade, so what does not match lies under a veil of the well's colour.
        int veil = theme.color(ThemeTokens.SURFACE_SUNKEN) & 0x00FFFFFF | VEIL;
        for (Item item : p.items()) {
            float y = at.y() + TITLE + item.place() / COLUMNS * cell + inset;
            if (y + 16 <= view.y() || y >= view.bottom()) continue;
            float x = at.x() + item.place() % COLUMNS * cell + inset;
            boolean dim = found != null && !found.contains(item.place());
            if (part == Part.ICON) {
                out.item(item.icon(), x, y, 16);
            } else if (part == Part.VEIL) {
                if (dim) out.fillRect(x, y, 16, 16, 0, veil);
            } else if (!dim && item.count() > 1) {
                String count = Integer.toString(item.count());
                out.text(count, x + 17 - context.measurer().width(count, TextStyle.BODY), y + 8, TextStyle.BODY,
                        theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
            }
        }
    }

    private void title(DrawList out, int index, Rect at) {
        Page p = shown.pages().get(index);
        // On a line of a list the press is the line's, and its tooltip says what it does.
        boolean lit = lit(index) && (!list(p) || active.place < 0);
        String note = !lit ? p.note() : !p.opens() ? p.closed() : (keys ? "Enter to " : "Click to ") + p.verb();
        float noteWidth = context.measurer().width(note, TextStyle.CAPTION);
        ColorRef noteColor = lit && p.opens() ? ThemeTokens.ACCENT_TEXT
                : !lit && p.tone() != Tone.NEUTRAL ? p.tone().text() : ThemeTokens.TEXT_MUTED;
        // Where both have no room the note gives way: without its name a page says nothing. What a press
        // does stays whole; the name was read before pointing at it.
        float room = at.width() - 4;
        if (!lit) noteWidth = Math.clamp(room - 4 - context.measurer().width(p.title(), TextStyle.MEDIUM), 0, noteWidth);
        else room -= noteWidth + 4;
        text(out, p.title(), at.x() + 2, at.y() + 2, room, TextStyle.MEDIUM,
                p.size() == 0 && !lit ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT);
        text(out, note, at.right() - 2 - noteWidth, at.y() + 2, noteWidth + 1, TextStyle.CAPTION, noteColor);
    }

    private void text(DrawList out, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(context, text, width, style), x, y, style, context.theme().color(color), TextShadow.NONE);
    }

    // ---- narration ------------------------------------------------------------------------------

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public boolean focusable() {
        return places.length > 0;
    }

    @Override
    public List<Component> children() {
        return other == null ? List.of(field, close) : List.of(other, field, close);
    }

    /** What is pointed at, or all of it: for the narrator. */
    @Override
    public String label() {
        if (close.isFocused()) return close.label() + ", button";
        if (other != null && other.isFocused()) return other.label() + ", button";
        if (active == null || active.page >= shown.pages().size()) {
            return shown.summary() + ". Type to search, Tab for the pages";
        }
        Page at = shown.pages().get(active.page);
        var text = new StringBuilder(at.title()).append(", ").append(at.note().replace(" · ", ", "));
        var row = row(active);
        if (row.isPresent()) {
            text.append(". ").append(row.get().name()).append(row.get().count().isEmpty() ? "" : " " + row.get().count());
            for (String part : List.of(row.get().where(), row.get().age())) if (!part.isEmpty()) text.append(", ").append(part);
            return text.append(row.get().opens() ? ". Enter: " + row.get().press() : at.closed().isEmpty() ? "" : ". " + at.closed())
                    .toString();
        }
        if (active.place >= 0) {
            text.append(". Slot ").append(active.place + 1).append(", ");
            var item = item(active);
            if (item.isEmpty()) text.append("empty");
            else {
                if (item.get().count() > 1) text.append(item.get().count()).append(" ");
                text.append(tip.map(ItemTip::name).orElse(item.get().icon()).replaceAll("§.", ""));
                if (at.found().isPresent() && !at.found().get().contains(active.place)) text.append(", no match");
            }
        }
        return text.append(at.opens() ? list(at) ? ". Enter to " + at.verb() : ". Enter opens the page" : ". " + at.closed()).toString();
    }
}
