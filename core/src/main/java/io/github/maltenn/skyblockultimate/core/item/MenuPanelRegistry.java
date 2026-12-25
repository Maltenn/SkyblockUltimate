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
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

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

    private final ClientThread thread;
    private final ErrorSink errors;
    /** Walked as it was at the start: reporting an error can switch the feature off, which removes its provider. */
    private final List<Entry> providers = new CopyOnWriteArrayList<>();
    private final DrawList drawList = new DrawList();
    private MenuContents built;
    private Theme builtTheme;
    private float builtWidth;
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
        providers.add(entry);
        dirty = true;
        return () -> {
            providers.remove(entry);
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
        // MenuItem equality includes the slot, even for two otherwise identical icons.
        if (hovered.equals(hoverItem) && menu.title().equals(hoverTitle)
                && shiftDown == hoverShift && theme == hoverTheme) {
            return hoverSize;
        }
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
                LayoutNode node = layout.layout(panel, Constraints.UNBOUNDED);
                layout.paint(node, 0, 0, theme, hoverList);
                hoverSize = new Size(node.width(), node.height());
                break;
            } catch (RuntimeException | LinkageError | AssertionError e) {
                hoverList.clear();
                errors.report(entry.owner(), "menu hover panel", e);
            }
        }
        return hoverSize;
    }

    /** Lays out the card of the part under the pointer; draw it with {@link #hoverDrawList}. Zero for none. */
    public Size card(PanelPart part, boolean shiftDown, Theme theme, ElementLayout layout) {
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
                    LayoutNode node = layout.layout(card, Constraints.UNBOUNDED);
                    layout.paint(node, 0, 0, theme, hoverList);
                    hoverSize = new Size(node.width(), node.height());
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

    /** Only constrain the column when its natural width exceeds the wider side of the menu. */
    public Size update(MenuContents contents, Theme theme, ElementLayout layout, float maxWidth) {
        if (!dirty && contents.equals(built) && theme == builtTheme && maxWidth == builtWidth) {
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
            return rebuild(contents, theme, maxWidth);
        } finally {
            CostMeter.leave(before);
        }
    }

    private Size rebuild(MenuContents contents, Theme theme, float maxWidth) {
        dirty = false;
        builtWidth = maxWidth;
        built = contents;
        builtTheme = theme;
        List<Element> panels = new ArrayList<>();
        List<Entry> shown = new ArrayList<>();
        parts = List.of();
        for (Entry entry : providers) {
            Id self = CostMeter.enter(entry.owner());
            try {
                Element panel = entry.provider().panel(contents);
                if (panel != null && !(panel instanceof Element.Empty)) {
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
