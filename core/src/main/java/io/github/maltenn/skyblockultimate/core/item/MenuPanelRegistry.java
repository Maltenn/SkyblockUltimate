package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutMemo;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The {@link MenuPanels} service. The platform hands it the open menu's contents every frame; the
 * panels are rebuilt into one cached draw list only when the contents or the theme change, or once
 * a second ({@link #tick}), so an open chest costs a replay per frame.
 */
public final class MenuPanelRegistry implements MenuPanels {
    static final int REFRESH_EVERY_TICKS = 20;
    /** Space between stacked panels, in GUI pixels. */
    static final float GAP = 4;

    private record Entry(Id owner, Provider provider, PartProvider parts) {
    }

    /** The room beside the menu. Its width is known; its height may depend on the side the panels take. */
    public interface Room {
        float maxWidth();

        /** @param naturalWidth how wide the panels would like to be, which decides their side */
        float maxHeight(float naturalWidth);

        /** That width, and any height. */
        static Room wide(float maxWidth) {
            return new Room() {
                @Override
                public float maxWidth() {
                    return maxWidth;
                }

                @Override
                public float maxHeight(float naturalWidth) {
                    return Float.POSITIVE_INFINITY;
                }
            };
        }
    }

    /** A card that does not show all its rows: where it is, and how far the wheel moves them. */
    private record Cut(Rect area, int card, int furthest) {
    }

    private List<Cut> cuts = List.of();
    /** How many rows down each card is, while one menu is open. */
    private final Map<Integer, Integer> moved = new HashMap<>();
    private String movedIn = "";

    /** Laying out and drawing all panels; what a provider does is on its feature's bill ({@link CostMeter}). */
    private static final Id CARD = Id.of("core.menu_panels");
    /** The part whose card {@link #hoverList} holds, or null. */
    private PanelPart cardPart;

    private record Part(Id owner, Rect area, PanelPart part) {
    }

    private List<Part> parts = List.of();

    private record HoverEntry(Id owner, HoverProvider provider) {}

    private final List<HoverEntry> hoverProviders = new ArrayList<>();
    private final DrawList hoverList = new DrawList();
    private String hoverTitle;
    private MenuItem hoverItem;
    private boolean hoverShift;
    private Theme hoverTheme;
    private Size hoverSize = Size.ZERO;
    private float hoverMaxWidth;
    private float hoverMaxHeight;
    private ElementLayout hoverFrom;
    private ElementLayout hoverNarrow;

    private final ClientThread thread;
    private final ErrorSink errors;
    /** Replaced, never changed: a provider may come or go while they are asked. */
    private List<Entry> providers = List.of();
    private final DrawList drawList = new DrawList();
    private MenuContents built;
    private Theme builtTheme;
    private float builtWidth;
    private float builtHeight;
    private float naturalWidth;

    public float naturalWidth() {
        return naturalWidth;
    }
    private Size size = Size.ZERO;
    /** Rows a provider hands over again while only the menu changed. A refresh, theme or width lays all out anew. */
    private final LayoutMemo rows = new LayoutMemo();
    private final LayoutMemo narrowRows = new LayoutMemo();
    private ElementLayout layoutOf;
    private ElementLayout wide;
    private ElementLayout narrow;
    private boolean dirty = true;
    private int ticks;

    public MenuPanelRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription add(Id owner, Provider provider) {
        return add(owner, provider, element -> Optional.empty());
    }

    @Override
    public Subscription add(Id owner, Provider provider, PartProvider partProvider) {
        thread.check("MenuPanels.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(provider),
                Objects.requireNonNull(partProvider));
        var more = new ArrayList<>(providers);
        more.add(entry);
        providers = List.copyOf(more);
        dirty = true;
        return () -> {
            var fewer = new ArrayList<>(providers);
            fewer.remove(entry);
            providers = List.copyOf(fewer);
            dirty = true;
        };
    }

    @Override
    public Subscription addHover(Id owner, HoverProvider provider) {
        thread.check("MenuPanels.addHover");
        HoverEntry entry = new HoverEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        hoverProviders.add(entry);
        hoverItem = null;
        return () -> {
            hoverProviders.remove(entry);
            hoverItem = null;
        };
    }

    public boolean hasHoverProviders() {
        return !hoverProviders.isEmpty();
    }

    public Size hover(Menu menu, MenuItem hovered, boolean shiftDown, Theme theme, ElementLayout layout) {
        return hover(menu, hovered, shiftDown, theme, layout, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY);
    }

    /** The card of the hovered slot, no larger than given: a wider one wraps its rows, a taller one folds them. */
    public Size hover(Menu menu, MenuItem hovered, boolean shiftDown, Theme theme, ElementLayout layout,
                      float maxWidth, float maxHeight) {
        // MenuItem equality includes the slot, even for two otherwise identical icons.
        if (hovered.equals(hoverItem) && menu.title().equals(hoverTitle)
                && shiftDown == hoverShift && theme == hoverTheme
                && maxWidth == hoverMaxWidth && maxHeight == hoverMaxHeight) {
            return hoverSize;
        }
        hoverMaxWidth = maxWidth;
        hoverMaxHeight = maxHeight;
        hoverItem = hovered;
        cardPart = null;
        hoverTitle = menu.title();
        hoverShift = shiftDown;
        hoverTheme = theme;
        hoverList.clear();
        hoverSize = Size.ZERO;
        for (HoverEntry entry : List.copyOf(hoverProviders)) {
            try {
                Element panel = entry.provider().panel(menu, hovered, shiftDown);
                if (panel == null || panel instanceof Element.Empty) continue;
                paintHover(panel, layout, theme, maxWidth, maxHeight);
                break;
            } catch (RuntimeException | LinkageError | AssertionError e) {
                hoverList.clear();
                errors.report(entry.owner(), "menu hover panel", e);
            }
        }
        return hoverSize;
    }

    private void paintHover(Element card, ElementLayout layout, Theme theme, float maxWidth, float maxHeight) {
        ElementLayout used = layout;
        Constraints limits = Constraints.UNBOUNDED;
        LayoutNode node = layout.layout(Element.column(GAP, card), limits);
        if (node.width() > maxWidth) {
            if (layout != hoverFrom) {
                hoverFrom = layout;
                hoverNarrow = layout.forNarrowPanels();
            }
            used = hoverNarrow;
            limits = Constraints.loose(maxWidth, Float.POSITIVE_INFINITY);
            node = used.layout(Element.column(GAP, card), limits);
        }
        if (node.height() > maxHeight) {
            var folded = PanelFold.fold(List.of(card), node, GAP, maxHeight, hintHeight(used), i -> 0, false);
            node = used.layout(Element.column(GAP, folded.panels()), limits);
        }
        used.paint(node, 0, 0, theme, hoverList);
        hoverSize = new Size(node.width(), node.height());
    }

    private static float hintHeight(ElementLayout layout) {
        return layout.layout(Ui.hint("+1"), Constraints.UNBOUNDED).height();
    }

    public Size card(PanelPart part, boolean shiftDown, Theme theme, ElementLayout layout) {
        return card(part, shiftDown, theme, layout, Float.POSITIVE_INFINITY);
    }

    /** Lays out the card of the part under the pointer; draw it with {@link #hoverDrawList}. Zero for none. */
    public Size card(PanelPart part, boolean shiftDown, Theme theme, ElementLayout layout, float maxHeight) {
        if (part == cardPart && shiftDown == hoverShift && theme == hoverTheme) {
            return hoverSize;
        }
        hoverItem = null; // the two share one draw list
        cardPart = part;
        hoverShift = shiftDown;
        hoverTheme = theme;
        hoverList.clear();
        hoverSize = Size.ZERO;
        if (part.card().isPresent()) {
            try {
                Element card = part.card().get().show(shiftDown);
                if (card != null && !(card instanceof Element.Empty)) {
                    paintHover(card, layout, theme, Float.POSITIVE_INFINITY, maxHeight);
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                hoverList.clear();
                errors.report(owner(part), "menu panel card", e);
            }
        }
        return hoverSize;
    }

    private Id owner(PanelPart part) {
        return parts.stream().filter(p -> p.part() == part).findFirst().map(Part::owner).orElse(CARD);
    }

    public DrawList hoverDrawList() {
        return hoverList;
    }

    /** Call once per client tick. */
    public void tick() {
        if (++ticks % REFRESH_EVERY_TICKS == 0) {
            refresh();
        }
    }

    /** Asks the providers again and measures anew in the next frame. */
    public void refresh() {
        hoverItem = null;
        dirty = true;
    }

    public boolean isEmpty() {
        return providers.isEmpty();
    }

    /**
     * Brings the cached panels up to date for these contents and returns their size; {@link Size#ZERO}
     * when nothing is shown. Call on the client thread, then replay {@link #drawList()}.
     */
    public Size update(MenuContents contents, Theme theme, ElementLayout layout) {
        return update(contents, theme, layout, Float.POSITIVE_INFINITY);
    }

    /** What the panels were last built for, for the client game test. */
    public MenuContents built() {
        return built;
    }

    /** Only constrain the column when its natural width exceeds the wider side of the menu. */
    public Size update(MenuContents contents, Theme theme, ElementLayout layout, float maxWidth) {
        return update(contents, theme, layout, Room.wide(maxWidth));
    }

    /** As above, and a column taller than the room folds its tallest cards ({@link PanelFold}). */
    public Size update(MenuContents contents, Theme theme, ElementLayout layout, Room room) {
        float maxWidth = room.maxWidth();
        if (!dirty && contents.equals(built) && theme == builtTheme && maxWidth == builtWidth
                && room.maxHeight(naturalWidth) == builtHeight) {
            return size;
        }
        Id before = CostMeter.enter(CARD);
        try {
            if (layout != layoutOf) {
                layoutOf = layout;
                wide = layout.remembering(rows);
                narrow = layout.forNarrowPanels().remembering(narrowRows);
                rows.clear();
                narrowRows.clear();
            } else if (dirty || theme != builtTheme || maxWidth != builtWidth) {
                rows.clear();
                narrowRows.clear();
            }
            return rebuild(contents, theme, room);
        } finally {
            CostMeter.leave(before);
        }
    }

    private Size rebuild(MenuContents contents, Theme theme, Room room) {
        float maxWidth = room.maxWidth();
        dirty = false;
        builtWidth = maxWidth;
        built = contents;
        builtTheme = theme;
        // Most menus (including terminals) ask every provider but show no cards.
        List<Element> panels = List.of();
        List<Entry> shown = List.of();
        parts = List.of();
        cuts = List.of();
        String title = contents.menu().isPresent() ? contents.menu().get().title() : "";
        if (!title.equals(movedIn)) {
            movedIn = title;
            moved.clear();
        }
        List<Entry> snapshot = providers;
        for (int index = 0; index < snapshot.size(); index++) {
            Entry entry = snapshot.get(index);
            Id self = CostMeter.enter(entry.owner());
            try {
                Element panel = entry.provider().panel(contents);
                if (panel != null && !(panel instanceof Element.Empty)) {
                    if (panels.isEmpty()) {
                        panels = new ArrayList<>();
                        shown = new ArrayList<>();
                    }
                    panels.add(panel);
                    shown.add(entry);
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "menu panel", e);
            } finally {
                CostMeter.leave(self);
            }
        }
        drawList.clear();
        if (panels.isEmpty()) {
            naturalWidth = 0;
            builtHeight = room.maxHeight(0);
            size = Size.ZERO;
            return size;
        }
        Element column = Element.column(GAP, panels);
        ElementLayout layout = wide;
        rows.begin();
        LayoutNode node = layout.layout(column, Constraints.UNBOUNDED);
        naturalWidth = node.width();
        if (naturalWidth > maxWidth) {
            layout = narrow;
            narrowRows.begin();
            node = layout.layout(column, Constraints.loose(maxWidth, Float.POSITIVE_INFINITY));
        }
        builtHeight = room.maxHeight(naturalWidth);
        if (builtHeight > 0 && node.height() > builtHeight) {
            var folded = PanelFold.fold(panels, node, GAP, builtHeight, hintHeight(layout),
                    card -> moved.getOrDefault(card, 0), true);
            node = layout.layout(Element.column(GAP, folded.panels().stream()
                            .filter(panel -> !(panel instanceof Element.Empty)).toList()),
                    layout == wide ? Constraints.UNBOUNDED : Constraints.loose(maxWidth, Float.POSITIVE_INFINITY));
            while (node.children().size() < shown.size()) shown.removeLast();
            List<Cut> found = new ArrayList<>();
            for (var cut : folded.folded()) area(node, 0, 0, cut, found);
            cuts = found;
        }
        layout.paint(node, 0, 0, theme, drawList);
        List<Part> found = new ArrayList<>();
        for (int i = 0; i < shown.size(); i++) {
            Entry entry = shown.get(i);
            try {
                parts(entry.owner(), node.children().get(i), node.childX()[i], node.childY()[i], entry.parts(), found);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "menu panel parts", e);
            }
        }
        parts = found;
        size = new Size(node.width(), node.height());
        return size;
    }

    private static void area(LayoutNode node, float x, float y, PanelFold.Folded cut, List<Cut> out) {
        if (node.element() == cut.element()) {
            out.add(new Cut(new Rect(x, y, node.width(), node.height()), cut.card(), cut.furthest()));
            return;
        }
        if (node.element() instanceof Element.Box) return;
        for (int i = 0; i < node.children().size(); i++) {
            area(node.children().get(i), x + node.childX()[i], y + node.childY()[i], cut, out);
        }
    }

    /**
     * The wheel over a point of the panels, positive for down. Moves the rows of a card that does not show them all.
     *
     * @return whether there is such a card, so the menu does not get the wheel as well
     */
    public boolean wheel(float x, float y, int rows) {
        for (Cut cut : cuts) {
            if (cut.area().contains(x, y)) {
                int from = Math.min(moved.getOrDefault(cut.card(), 0), cut.furthest());
                int to = Math.clamp(from + rows, 0, cut.furthest());
                if (to != from) {
                    moved.put(cut.card(), to);
                    refresh();
                }
                return true;
            }
        }
        return false;
    }

    private static void parts(Id owner, LayoutNode node, float x, float y, PartProvider provider, List<Part> out) {
        Optional<PanelPart> part = provider.part(node.element());
        if (part.isPresent()) {
            out.add(new Part(owner, new Rect(x, y, node.width(), node.height()), part.get()));
            return;
        }
        for (int i = 0; i < node.children().size(); i++) {
            parts(owner, node.children().get(i), x + node.childX()[i], y + node.childY()[i], provider, out);
        }
    }

    /** What lies under a point of the last {@link #update}, relative to the panels' top left corner. */
    public Optional<PanelPart> partAt(float x, float y) {
        for (Part part : parts) {
            if (part.area().contains(x, y)) {
                return Optional.of(part.part());
            }
        }
        return Optional.empty();
    }

    public DrawList drawList() {
        return drawList;
    }
}
