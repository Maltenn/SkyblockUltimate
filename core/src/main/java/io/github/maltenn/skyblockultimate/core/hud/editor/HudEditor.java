package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.hud.HeldLayer;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.hud.AutoAnchor;
import io.github.maltenn.skyblockultimate.core.hud.Dock;
import io.github.maltenn.skyblockultimate.core.hud.EditHistory;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.CardFlow;
import io.github.maltenn.skyblockultimate.core.hud.CardPlaces;
import io.github.maltenn.skyblockultimate.core.hud.PlacementResolver;
import io.github.maltenn.skyblockultimate.core.hud.ScreenProfile;
import io.github.maltenn.skyblockultimate.core.hud.Snapper;
import io.github.maltenn.skyblockultimate.core.hud.StandIns;
import io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The HUD editor's model: everything the editor screen does, without drawing. The platform screen
 * forwards input in GUI pixels and draws with {@link HudEditorView}.
 *
 * <p>It shows every registered widget (hidden ones as ghosts); drags with snapping and guide lines
 * (Alt turns snapping off); auto-anchors on drop; attaches to a widget or vanilla element when a
 * drop snaps to it on both axes; scales from corner handles around the opposite corner; has
 * multi-select (Ctrl+click, box select, Ctrl+A) with group move, align, distribute and centre;
 * lock, hide and reset; undo and redo of every action; per-context editing; and a resolution
 * preview of other screens.
 */
public final class HudEditor {
    /** Distance in layout pixels within which snapping happens. */
    public static final float SNAP_DISTANCE = 4;
    /** Half the size of a corner handle, in layout pixels. */
    public static final float HANDLE = 3;
    public static final float SCALE_STEP = 0.1f;

    /** Edges and centres for {@link #align(Edge)}. */
    public enum Edge { LEFT, CENTER_X, RIGHT, TOP, CENTER_Y, BOTTOM }

    private enum Mode { NONE, MOVE, RESIZE, MARQUEE }

    private final HudLayout layout;
    private final WidgetCatalog catalog;
    private final EditHistory history = new EditHistory();
    private final Consumer<Id> openSettings;
    private final LinkedHashSet<Id> selection = new LinkedHashSet<>();
    /** The card last picked in the list at each place where cards take turns. */
    private final Map<Id, Id> faces = new HashMap<>();

    private Id scope;
    /** The activity whose cards are on the canvas, or null for the cards on the HUD now. */
    private String activity;
    private Id currentContext;
    private float guiWidth = 1;
    private float guiHeight = 1;
    private float guiScale = 1;
    private Map<VanillaElement, Rect> vanillaGui = Map.of();
    private Set<VanillaElement> keepClear = Set.of();
    private List<Rect> reserved = List.of();
    private ScreenProfile preview;
    private boolean snapping = true;
    private float grid;

    private Map<Id, Rect> rects = Map.of();
    /** Where the placements alone put the cards, before {@link CardFlow} made room. */
    private Map<Id, Rect> raw = Map.of();
    /** {@link #rects} and {@link #raw} when the drag began: the other cards hold still until the drop. */
    private Map<Id, Rect> heldRects = Map.of();
    private Map<Id, Rect> heldRaw = Map.of();
    private Map<Id, Dock.Side> heldDock = Map.of();
    private Set<Id> offCanvas = Set.of();
    /** Cards that are not here but that others hang on. */
    private Map<Id, Placement> standIns = Map.of();
    /** The cards {@link #rects} is for: a feature switched on or off changes them. */
    private List<Id> resolvedIds = List.of();
    private int resolvedRevision = -1;
    private boolean screenChanged = true;
    /** The cards in the docked columns ({@link Dock}), as wide as those are, and our scoreboard over the right one. */
    private Map<Id, Dock.Side> docked = Map.of();
    private Map<Dock.Side, Float> dockWidths = Map.of();
    private Rect board;

    private Mode mode = Mode.NONE;
    private float startX;
    private float startY;
    private final Map<Id, WidgetLayout> rawBefore = new HashMap<>();
    private final Map<Id, Rect> startRects = new HashMap<>();
    private final Map<Id, Placement> startPlacements = new HashMap<>();
    private final Set<Id> marqueeBase = new HashSet<>();
    private List<Id> roots = List.of();
    private Snapper.Result lastSnap;
    private Id resizing;
    private Anchor resizeCorner;
    private List<Snapper.Guide> guides = List.of();
    private Rect marquee;

    /**
     * @param openSettings called with a widget's settings link on right-click
     */
    public HudEditor(HudLayout layout, WidgetCatalog catalog, Consumer<Id> openSettings) {
        this.layout = layout;
        this.catalog = catalog;
        this.openSettings = openSettings;
    }

    // ---- Screen, scope and preview -------------------------------------------------------------

    /** The real screen in GUI pixels, and where the vanilla HUD elements are (GUI pixels). */
    public void setScreen(float width, float height, float scale, Map<VanillaElement, Rect> vanilla) {
        guiWidth = width;
        guiHeight = height;
        guiScale = scale;
        vanillaGui = vanilla.isEmpty() ? Map.of() : new EnumMap<>(vanilla);
        screenChanged = true;
    }

    /**
     * Shows the layout as it would look on another screen, or on the real one for {@code null}.
     * The simulated screen is drawn fitted into the real one; input is mapped back automatically.
     */
    public void setPreview(ScreenProfile profile) {
        preview = profile;
        screenChanged = true;
    }

    public ScreenProfile preview() {
        return preview;
    }

    /**
     * Which layout edits go to: {@code null} for the base layout (everywhere), or a context such as
     * {@code island.garden} for an override there only.
     */
    public void setScope(Id value) {
        cancelDrag();
        scope = value;
        resolvedRevision = -1;
    }

    public void toggleHeld() {
        setScope(HeldLayer.is(scope) ? HeldLayer.parent(scope) : HeldLayer.of(scope));
    }

    public Id scope() {
        return scope;
    }

    /** The context the player is in now, so the editor can warn when editing another one. */
    public void setCurrentContext(Id value) {
        currentContext = value;
    }

    /** True when edits apply to a context the player is not in right now. */
    public boolean editingElsewhere() {
        Id normal = HeldLayer.is(scope) ? HeldLayer.parent(scope) : scope;
        return normal != null && !normal.equals(currentContext);
    }

    public void setSnapping(boolean value) {
        snapping = value;
    }

    public boolean snapping() {
        return snapping;
    }

    /** Grid size in layout pixels for moves that do not snap; 0 turns the grid off. */
    public void setGrid(float value) {
        grid = Math.max(0, value);
    }

    public HudLayout layout() {
        return layout;
    }

    public WidgetCatalog catalog() {
        return catalog;
    }

    public EditHistory history() {
        return history;
    }

    // ---- Coordinates (the only conversion from GUI pixels) --------------------------------------

    /** The HUD space being edited: the real screen, or the previewed one. */
    public HudSpace space() {
        return preview == null ? HudSpace.of(guiWidth, guiHeight, guiScale, layout)
                : HudSpace.of(preview.guiWidth(), preview.guiHeight(), preview.guiScale(), layout);
    }

    /** The edited screen in layout space. */
    public Rect screen() {
        return space().screen();
    }

    /** Scale from the edited screen's GUI pixels to real GUI pixels; 1 without preview. */
    public float viewScale() {
        if (preview == null) {
            return 1;
        }
        return Math.min(guiWidth * 0.9f / preview.guiWidth(), guiHeight * 0.9f / preview.guiHeight());
    }

    public float viewOffsetX() {
        return preview == null ? 0 : (guiWidth - preview.guiWidth() * viewScale()) / 2;
    }

    public float viewOffsetY() {
        return preview == null ? 0 : (guiHeight - preview.guiHeight() * viewScale()) / 2;
    }

    /** Converts a real GUI x coordinate into edited layout space. */
    public float toLayoutX(float guiX) {
        return space().toLayout((guiX - viewOffsetX()) / viewScale());
    }

    public float toLayoutY(float guiY) {
        return space().toLayout((guiY - viewOffsetY()) / viewScale());
    }

    // ---- Layout state ---------------------------------------------------------------------------

    /** The entry that applies to a widget in the edited scope, falling back to its default. */
    public WidgetLayout entry(Id widget) {
        return layout.shown(widget, stored(widget));
    }

    private WidgetLayout stored(Id widget) {
        if (HeldLayer.is(scope)) {
            boolean replace = catalog.heldReplaces();
            return layout.effectiveHeld(widget, HeldLayer.parent(scope), replace).map(e -> e.at(() -> catalog.defaultPlacement(widget))).orElseGet(() -> {
                WidgetLayout fallback = catalog.defaultLayout(widget);
                return replace ? fallback.withHidden(true) : fallback;
            });
        }
        return layout.effective(widget, scope).map(e -> e.at(() -> catalog.defaultPlacement(widget)))
                .orElseGet(() -> catalog.defaultLayout(widget));
    }

    /** Where the player put a card that is not here now, if anywhere. */
    private Optional<WidgetLayout> placed(Id widget) {
        return HeldLayer.is(scope) ? layout.effectiveHeld(widget, HeldLayer.parent(scope), catalog.heldReplaces())
                : layout.effective(widget, scope);
    }

    private Placement placementOf(Id widget) {
        Placement away = standIns.get(widget);
        return away != null ? away : entry(widget).placement();
    }

    /** The same for a card that others stand under, or null when it is not installed at all. */
    private Placement knownPlacement(Id widget) {
        return standIns.containsKey(widget) || catalog.widgets().contains(widget) ? placementOf(widget) : null;
    }

    /**
     * The widgets the editor lists and places, in drawing order: every installed widget except the
     * mod's own panels (round 5: the editor never shows "Mod notices").
     */
    public List<Id> widgets() {
        List<Id> out = new ArrayList<>();
        for (Id id : catalog.widgets()) {
            if (catalog.listed(id)) {
                out.add(id);
            }
        }
        return out;
    }

    /**
     * Every widget's rectangle in layout space, as placed (not clamped). A widget that is not on
     * the canvas has a zero-size rectangle at its anchor.
     */
    public Map<Id, Rect> rects() {
        Set<Id> off = new HashSet<>();
        dropGone();
        List<Id> ids = widgets();
        for (Id id : ids) {
            if (!onCanvas(id)) {
                off.add(id);
            }
        }
        if (resolvedRevision != layout.revision() || screenChanged || !off.equals(offCanvas) || !ids.equals(resolvedIds)) {
            if (mode == Mode.MOVE || mode == Mode.RESIZE) {
                layOut(ids, off, !heldDock.isEmpty(), false);
            } else if (bursts(ids, off) || !layOut(ids, off, true, false) && !layOut(ids, off, false, false)
                    && !layOut(ids, off, false, true) && !layOut(ids, off, true, true)) {
                layOut(ids, off, false, true);
            }
            resolvedRevision = layout.revision();
            screenChanged = false;
            offCanvas = off;
            resolvedIds = ids;
        }
        return rects;
    }

    /** Whether the cards on the canvas need more room than the screen has, so that no arrangement is worth trying. */
    private boolean bursts(List<Id> ids, Set<Id> off) {
        double need = 0;
        for (Id id : ids) {
            if (!off.contains(id)) {
                Size size = catalog.previewSize(catalog.place(id).equals(id) ? face(id) : id);
                float scale = placementOf(id).scale();
                need += (double) size.width() * size.height() * scale * scale;
            }
        }
        return need > (double) screen().width() * screen().height();
    }

    /**
     * Places every card.
     *
     * @param dock whether the columns are docked, where that is switched on
     * @param force for a screen that is too full: keeps the columns, as {@link Dock#flow} does, or lets separate cards lie on the
     *     scoreboard
     * @return whether it holds them all; without a docked card always true, as there is no other way
     */
    private boolean layOut(List<Id> ids, Set<Id> off, boolean dock, boolean force) {
        Map<Id, Size> sizes = new LinkedHashMap<>();
        for (Id id : ids) {
            sizes.put(id, catalog.previewSize(catalog.place(id).equals(id) ? face(id) : id));
        }
        Map<Id, Size> places = new LinkedHashMap<>(sizes);
        places.keySet().removeIf(id -> !catalog.place(id).equals(id));
        StandIns away = StandIns.of(places, id -> entry(id).placement(), catalog, this::placed).sharing(layout.cardScale());
        standIns = away.placements();
        Set<Id> empty = new HashSet<>(off);
        standIns.keySet().forEach(id -> {
            sizes.put(id, Size.ZERO);
            empty.add(id);
        });
        dock(dock ? catalog.dock() : null, away, off, sizes);
        stretchStacks(ids, off, sizes);
        raw = PlacementResolver.resolve(this::placementOf, sizes, empty, screen(), vanillaLayout());
        rects = new HashMap<>(raw);
        if (mode == Mode.MOVE || mode == Mode.RESIZE) {
            hold();
            return true;
        }
        return flow(ids, away, sizes, empty, dock, force);
    }

    /** Finds the cards of the docked columns, as on the HUD, and gives them the columns' widths. */
    private void dock(Dock.Widths widths, StandIns away, Set<Id> off, Map<Id, Size> sizes) {
        docked = widths == null ? Map.of() : Dock.sides(away.order(), this::knownPlacement, id -> {
            if (CardFlow.docked(placementOf(id)) || id.value().startsWith("sbu.alert") || catalog.moves(id) != null
                    || board() == null && Dock.onBoard(placementOf(id))) {
                return false;
            }
            return standIns.containsKey(id) ? away.untouched().contains(id)
                    : !entry(id).sized() && CardFlow.untouched(entry(id).placement(), catalog.defaultPlacement(id));
        });
        Map<Dock.Side, Float> widest = new EnumMap<>(Dock.Side.class);
        docked.forEach((id, side) -> {
            if (sizes.containsKey(id) && !standIns.containsKey(id)) {
                Size size = catalog.dockedSize(cardAt(id), onBoard(id));
                sizes.put(id, size);
                if (!off.contains(id) && catalog.docks(cardAt(id))) {
                    widest.merge(side, size.width() * placementOf(id).scale(), Math::max);
                }
            }
        });
        if (widths == null) {
            return;
        }
        dockWidths = Dock.widths(widest, widths, layout.cardScale(), board() == null ? 0 : board().width());
        docked.forEach((id, side) -> {
            if (!off.contains(id) && !standIns.containsKey(id) && catalog.docks(cardAt(id))) {
                sizes.computeIfPresent(id, (i, size) -> new Size(dockWidths.get(side) / placementOf(id).scale(), size.height()));
            }
        });
    }

    /** Whether a card stood in a docked column at the last {@link #rects}, where its badge is inside the panel. */
    public boolean docked(Id widget) {
        return docked.containsKey(widget);
    }

    /** Whether a docked card hangs in the column of our scoreboard, so that it looks like a part of it. */
    public boolean onBoard(Id widget) {
        return docked.get(widget) == Dock.Side.RIGHT && board() != null;
    }

    /** The card drawn at a place, or the card itself. */
    private Id cardAt(Id id) {
        return catalog.place(id).equals(id) ? face(id) : id;
    }

    /** Our scoreboard in layout space, on the real screen only. */
    private Rect board() {
        return board == null || preview != null ? null : space().toLayout(board);
    }

    /** Where our own scoreboard shows, in GUI pixels, or null: the right column hangs under it, as on the HUD. */
    public void setBoard(Rect place) {
        if (!java.util.Objects.equals(place, board)) {
            board = place;
            screenChanged = true;
        }
    }

    /** Cards in one stack that are nearly as wide as its widest take that width, as on the HUD. */
    private void stretchStacks(List<Id> ids, Set<Id> off, Map<Id, Size> sizes) {
        List<Id> shown = ids.stream().filter(id -> !off.contains(id) && !docked.containsKey(id)).toList();
        Map<Id, Id> roots = CardFlow.stackRoots(shown, id -> ids.contains(id) || standIns.containsKey(id) ? placementOf(id) : null);
        Map<Id, Float> widest = new HashMap<>();
        roots.forEach((id, root) -> widest.merge(root, sizes.get(id).width(), Math::max));
        roots.forEach((id, root) -> sizes.computeIfPresent(id,
                (i, size) -> new Size(CardFlow.width(size.width(), widest.get(root)), size.height())));
    }

    /** The game elements cards at their default spot keep clear of, the same as on the HUD. */
    public void setKeepClear(Set<VanillaElement> elements) {
        if (!keepClear.equals(elements)) {
            keepClear = Set.copyOf(elements);
            screenChanged = true;
        }
    }

    /** The places cards at their default spot keep out of, in GUI pixels, the same as on the HUD. */
    public void setReserved(List<Rect> places) {
        if (!reserved.equals(places)) {
            reserved = List.copyOf(places);
            screenChanged = true;
        }
    }

    /** Cards at their default spot make room, as on the HUD (round 8). */
    private boolean flow(List<Id> ids, StandIns away, Map<Id, Size> sizes, Set<Id> empty, boolean dock, boolean force) {
        Set<Id> free = new HashSet<>(away.untouched());
        Set<Id> bars = new HashSet<>();
        for (Id id : away.untouched()) {
            if (CardFlow.docked(placementOf(id))) {
                bars.add(id);
            }
        }
        Set<Id> loose = new HashSet<>();
        for (Id id : ids) {
            if (id.value().startsWith("sbu.alert") || catalog.moves(id) != null) {
                loose.add(id); // a part of the game's HUD is where it is: cards keep clear of it as a reserved place
            } else if (!CardFlow.aimed(entry(id).placement())
                    && CardFlow.untouched(entry(id).placement(), catalog.defaultPlacement(id))) {
                free.add(id);
                if (CardFlow.docked(entry(id).placement())) {
                    bars.add(id);
                }
            }
        }
        java.util.function.ToDoubleFunction<Id> hang = id -> standIns.containsKey(id) || docked.containsKey(id) ? 0 : catalog.hang(catalog.place(id).equals(id) ? face(id) : id)
                * entry(id).placement().scale();
        List<Rect> fixed = java.util.stream.Stream.concat(java.util.stream.Stream.of(CardFlow.sight(screen())),
                keepClear.stream().map(vanillaLayout()::get).filter(java.util.Objects::nonNull)).toList();
        List<Rect> kept = preview == null ? reserved.stream().map(space()::toLayout).toList() : List.of();
        Dock.Scene scene = new Dock.Scene(away.order(), this::knownPlacement, docked,
                id -> catalog.sharesPanels(onBoard(id)) && !standIns.containsKey(id) && catalog.docks(cardAt(id)), dockWidths, free, bars, loose,
                fixed, kept, hang, board(), screen());
        if (!docked.isEmpty()) {
            boolean fits = Dock.flow(rects, scene, known -> PlacementResolver.resolve(this::placementOf, sizes, empty, screen(),
                    vanillaLayout(), known), force) != null;
            CardFlow.clearSight(rects, free, screen());
            return fits;
        }
        CardFlow.flow(rects, away.order(), this::placementOf, free, bars, loose, fixed, kept, hang, screen());
        CardFlow.clearSight(rects, free, screen());
        return dock || !Dock.crowded(rects, scene, !force);
    }

    /**
     * During a drag the other cards keep the place they had, so nothing moves under the pointer;
     * a card attached to the dragged one follows it. They make room when it is dropped.
     */
    private void hold() {
        for (Map.Entry<Id, Rect> e : rects.entrySet()) {
            Id id = e.getKey();
            Rect was = heldRects.get(id);
            Rect from = heldRaw.get(id);
            if (startRects.containsKey(id) || was == null || from == null) {
                continue;
            }
            Rect now = e.getValue();
            if (docked.containsKey(id)) {
                e.setValue(was); // the column may get narrower without the dragged card: after the drop
            } else if (heldDock.containsKey(id)) {
                continue; // it hung on the dragged card and leaves the dock with it
            } else {
                e.setValue(now.withPosition(was.x() + now.x() - from.x(), was.y() + now.y() - from.y()));
            }
        }
    }

    private void startHolding() {
        heldRects = rects();
        heldRaw = raw;
        heldDock = docked;
    }

    /** Lets the cards settle again after a drag. */
    private void release() {
        heldRects = Map.of();
        heldRaw = Map.of();
        heldDock = Map.of();
        resolvedRevision = -1;
    }

    /** The cards that take turns at this card's place (itself alone for most). */
    public List<Id> turns(Id widget) {
        return catalog.turns(catalog.place(widget));
    }

    /**
     * Which card the canvas draws at a place (round 12): the one picked in the list, else the one on
     * the HUD now, else the first that is switched on.
     */
    public Id face(Id place) {
        List<Id> cards = catalog.turns(place);
        Id picked = faces.get(place);
        if (picked != null && cards.contains(picked)) {
            return picked;
        }
        if (activity != null && place.equals(CardPlaces.ACTIVITY)) {
            var own = cards.stream().filter(id -> !entry(id).hidden() && Activities.of(id).equals(activity)).toList();
            if (!own.isEmpty()) {
                return own.stream().filter(catalog::live).findFirst().orElse(own.getFirst());
            }
        }
        return cards.stream().filter(id -> !entry(id).hidden() && catalog.live(id)).findFirst()
                .or(() -> cards.contains(place) && !entry(place).hidden() ? java.util.Optional.of(place) : java.util.Optional.empty())
                .or(() -> cards.stream().filter(id -> !entry(id).hidden()).findFirst())
                .orElse(cards.getLast());
    }

    /** Whether a list row is the picked card: it is selected and the canvas shows it. */
    public boolean picked(Id widget) {
        Id place = catalog.place(widget);
        return selection.contains(place) && face(place).equals(widget);
    }

    /** Whether nothing shows at a place: every card that takes turns there is switched off. */
    public boolean off(Id place) {
        return catalog.turns(place).stream().allMatch(id -> entry(id).hidden());
    }

    /** Shows or hides one card of the list, not the others at its place. */
    public void toggleCard(Id widget) {
        boolean hidden = entry(widget).hidden();
        remember(List.of(widget));
        layout.put(scope, widget, entry(widget).withHidden(!hidden));
        commit(hidden ? "Show" : "Hide");
    }

    /**
     * Whether a widget is drawn on the canvas (round 5: the canvas shows only real cards). A card
     * is when it is on the HUD now (shown and with something to show here), and any card while it
     * is selected (picked in the widget list), so it can be placed. With an activity open (round 11)
     * its switched-on cards are there too, wherever the player is, beside the always-on ones; cards of
     * other activities are not.
     */
    public boolean onCanvas(Id widget) {
        if (standIns.containsKey(widget) || !catalog.place(widget).equals(widget)) {
            return false; // not there, or drawn at the place it shares
        }
        if (selection.contains(widget)) {
            return true;
        }
        if (off(widget)) {
            return false;
        }
        String of = Activities.of(widget);
        boolean live = catalog.turns(widget).stream().anyMatch(id -> !entry(id).hidden() && catalog.live(id));
        if (activity != null && widget.equals(CardPlaces.ACTIVITY)) {
            return live || catalog.turns(widget).stream().anyMatch(id -> !entry(id).hidden() && Activities.of(id).equals(activity));
        }
        return activity == null ? live : of.equals(activity) || of.equals(Activities.ALWAYS) && live && !passing(widget);
    }

    /** An alert that happens to be up right now is gone in seconds: nothing to keep an activity's cards clear of. */
    private static boolean passing(Id widget) {
        return widget.value().startsWith("sbu.alert");
    }

    /** Shows one activity's cards on the canvas ({@link Activities#ALL}), or the cards on the HUD now for null. */
    public void setActivity(String value) {
        if (!java.util.Objects.equals(value, activity)) {
            cancelDrag();
            selection.clear();
            activity = value;
            resolvedRevision = -1;
        }
    }

    public String activity() {
        return activity;
    }

    /** An always-on card while another activity is open: there to keep clear of, drawn quieter. */
    public boolean background(Id widget) {
        return activity != null && !selection.contains(widget) && !Activities.of(widget).equals(activity);
    }

    /** Vanilla HUD elements in edited layout space. Not available during resolution preview. */
    public Map<VanillaElement, Rect> vanillaLayout() {
        if (preview != null) {
            return Map.of();
        }
        Map<VanillaElement, Rect> out = new EnumMap<>(VanillaElement.class);
        HudSpace space = space();
        catalog.vanilla(vanillaGui, layout, HeldLayer.is(scope) ? HeldLayer.parent(scope) : scope, space)
                .forEach((k, v) -> out.put(k, space.toLayout(v)));
        return out;
    }

    public Set<Id> selection() {
        dropGone();
        return Set.copyOf(selection);
    }

    public List<Snapper.Guide> guides() {
        return guides;
    }

    /** The box-select rectangle while dragging one, else {@code null}. */
    public Rect marquee() {
        return marquee;
    }

    /** Pairs of visible widgets that overlap, for the overlap highlight. */
    public List<List<Id>> overlaps() {
        List<Id> visible = new ArrayList<>();
        for (Id id : widgets()) {
            if (onCanvas(id) && catalog.moves(id) == null) {
                visible.add(id);
            }
        }
        Map<Id, Rect> r = rects();
        List<List<Id>> out = new ArrayList<>();
        for (int i = 0; i < visible.size(); i++) {
            for (int j = i + 1; j < visible.size(); j++) {
                Rect a = r.get(visible.get(i));
                Rect b = r.get(visible.get(j));
                // Compared where they are drawn: a card pushed past the edge is held on screen.
                if (a != null && b != null
                        && PlacementResolver.clamp(a, screen()).intersects(PlacementResolver.clamp(b, screen()))) {
                    out.add(List.of(visible.get(i), visible.get(j)));
                }
            }
        }
        return out;
    }

    /** Topmost widget at a layout-space point, preferring selected ones. */
    public Id widgetAt(float x, float y) {
        List<Id> order = widgets();
        for (int i = order.size() - 1; i >= 0; i--) {
            Id id = order.get(i);
            if (selection.contains(id) && contains(id, x, y)) {
                return id;
            }
        }
        for (int i = order.size() - 1; i >= 0; i--) {
            if (contains(order.get(i), x, y)) {
                return order.get(i);
            }
        }
        return null;
    }

    /** Hit-tested where the card is drawn: a card pushed past the edge is held on screen. */
    private boolean contains(Id id, float x, float y) {
        Rect r = rects().get(id);
        return r != null && onCanvas(id) && PlacementResolver.clamp(r, screen()).contains(x, y);
    }

    // ---- Pointer --------------------------------------------------------------------------------

    /** A press, in real GUI pixels. */
    public void pointerDown(PointerEvent gui) {
        if (mode != Mode.NONE) {
            return;
        }
        float x = toLayoutX(gui.x());
        float y = toLayoutY(gui.y());
        if (gui.button() == PointerEvent.RIGHT) {
            Id hit = widgetAt(x, y);
            if (hit != null) {
                openSettings.accept(catalog.settingsLink(hit));
            }
            return;
        }
        if (gui.button() != PointerEvent.LEFT) {
            return;
        }
        startX = x;
        startY = y;
        if (selection.size() == 1) {
            Id only = selection.iterator().next();
            Anchor corner = cornerAt(only, x, y);
            if (corner != null && !entry(only).locked()) {
                remember(List.of(only));
                startHolding();
                mode = Mode.RESIZE;
                resizing = only;
                resizeCorner = corner;
                return;
            }
        }
        Id hit = widgetAt(x, y);
        if (hit == null) {
            if (!gui.ctrl()) {
                selection.clear();
            }
            mode = Mode.MARQUEE;
            marqueeBase.clear();
            marqueeBase.addAll(selection);
            marquee = new Rect(x, y, 0, 0);
            return;
        }
        if (gui.ctrl()) {
            if (selection.contains(hit)) {
                selection.remove(hit);
                return;
            }
            selection.add(hit);
        } else if (!selection.contains(hit)) {
            selection.clear();
            selection.add(hit);
        }
        List<Id> moving = unlockedSelection();
        List<Id> movingRoots = rootsOf(moving);
        if (movingRoots.isEmpty()) {
            return;
        }
        remember(movingRoots);
        startHolding();
        Map<Id, Rect> r = rects();
        for (Id id : moving) {
            startRects.put(id, alone(id, r.get(id)));
        }
        roots = movingRoots;
        mode = Mode.MOVE;
    }

    /** The rectangle of a card that leaves its stack: its own width again, so it snaps as it is drawn. */
    private Rect alone(Id id, Rect inStack) {
        Placement p = entry(id).placement();
        Size own = catalog.previewSize(face(id));
        float width = own.width() * p.scale();
        return new Rect(inStack.x() + p.self().fx() * (inStack.width() - width), inStack.y(), width,
                docked.containsKey(id) ? own.height() * p.scale() : inStack.height());
    }

    /** A move with the button held, in real GUI pixels. */
    public void pointerMove(PointerEvent gui) {
        float x = toLayoutX(gui.x());
        float y = toLayoutY(gui.y());
        switch (mode) {
            case MOVE -> drag(x - startX, y - startY, snapping && !gui.alt());
            case RESIZE -> resize(x, y);
            case MARQUEE -> {
                marquee = Rect.between(startX, startY, x, y);
                selection.clear();
                selection.addAll(marqueeBase);
                for (Id id : widgets()) {
                    Rect r = rects().get(id);
                    if (r != null && onCanvas(id) && r.intersects(marquee)) {
                        selection.add(id);
                    }
                }
            }
            case NONE -> hovered = widgetAt(x, y);
        }
    }

    /** The widget under the pointer when nothing is being dragged, or null. */
    public Id hovered() {
        return mode == Mode.NONE ? hovered : null;
    }

    /** The pointer left the canvas (for example onto the editor's controls). */
    public void clearHover() {
        hovered = null;
    }

    /** The release, in real GUI pixels. Commits the drag or resize as one undoable edit. */
    public void pointerUp(PointerEvent gui) {
        finishDrag();
    }

    private void finishDrag() {
        switch (mode) {
            case MOVE -> finishMove();
            case RESIZE -> commit("Resize");
            default -> {
            }
        }
        mode = Mode.NONE;
        marquee = null;
        guides = List.of();
        lastSnap = null;
        roots = List.of();
        release();
    }

    private Id hovered;

    public boolean dragging() {
        return mode != Mode.NONE;
    }

    private void drag(float dx, float dy, boolean snap) {
        Rect group = null;
        for (Rect r : startRects.values()) {
            group = group == null ? r : group.union(r);
        }
        if (group == null) {
            return;
        }
        Rect moved = group.translate(dx, dy);
        lastSnap = null;
        guides = List.of();
        if (snap) {
            lastSnap = Snapper.snap(moved, snapCandidates(), SNAP_DISTANCE);
            dx += lastSnap.dx();
            dy += lastSnap.dy();
            guides = lastSnap.guides();
        }
        if (grid > 0) {
            if (lastSnap == null || lastSnap.x() == null) {
                dx += Math.round(moved.x() / grid) * grid - moved.x();
            }
            if (lastSnap == null || lastSnap.y() == null) {
                dy += Math.round(moved.y() / grid) * grid - moved.y();
            }
        }
        for (Id id : roots) {
            Placement p = startPlacements.get(id);
            Rect to = startRects.get(id).translate(dx, dy);
            layout.put(scope, id, entry(id).withPlacement(PlacementResolver.offsetFor(p, to, targetRect(p))));
        }
    }

    private void finishMove() {
        Placement attach = null;
        if (lastSnap != null && roots.size() == 1 && catalog.moves(roots.get(0)) == null) {
            attach = lastSnap.attachment(startPlacements.get(roots.get(0)).scale());
        }
        Map<Id, Rect> now = rects();
        for (Id id : roots) {
            Rect at = now.get(id);
            Placement p = entry(id).placement();
            Placement next;
            if (attach != null) {
                next = PlacementResolver.offsetFor(attach, at, targetRect(attach));
            } else if (samePlace(p, startPlacements.get(id))) {
                next = startPlacements.get(id);
            } else {
                // Dropped freely: anchor to the screen, which also detaches it from a parent.
                // Never on top of a card the player placed (round 11); default cards make room by themselves.
                // A part of the game's HUD goes exactly where it is dropped, also onto a card.
                next = AutoAnchor.placementFor(catalog.moves(id) != null ? at
                        : CardFlow.nearestFree(at, placed(now), screen()), screen(), p.scale());
            }
            layout.put(scope, id, entry(id).withPlacement(next));
        }
        commit(attach != null ? "Attach" : "Move");
    }

    /** The other cards on the canvas that hold their place: not dragged along, and not at their default spot. */
    private List<Rect> placed(Map<Id, Rect> now) {
        List<Rect> out = new ArrayList<>();
        for (Id id : widgets()) {
            if (onCanvas(id) && !roots.contains(id) && !dependsOnAny(id, Set.copyOf(roots))
                    && !id.value().startsWith("sbu.alert") && catalog.moves(id) == null
                    && !CardFlow.untouched(entry(id).placement(), catalog.defaultPlacement(id))) {
                out.add(PlacementResolver.clamp(now.get(id), screen()));
            }
        }
        return out;
    }

    private static boolean samePlace(Placement a, Placement b) {
        return a.withOffset(0, 0).equals(b.withOffset(0, 0)) && Math.abs(a.offsetX() - b.offsetX()) < 0.01f
                && Math.abs(a.offsetY() - b.offsetY()) < 0.01f;
    }

    private void resize(float x, float y) {
        Placement p = startPlacements.get(resizing);
        Rect r0 = startRects.get(resizing);
        if (r0 == null || r0.width() <= 0 || r0.height() <= 0) {
            return;
        }
        // The corner opposite the dragged one stays where it is.
        float ox = r0.x() + (1 - resizeCorner.fx()) * r0.width();
        float oy = r0.y() + (1 - resizeCorner.fy()) * r0.height();
        float ratio = Math.max(Math.abs(x - ox) / r0.width(), Math.abs(y - oy) / r0.height());
        Placement scaled = p.withScale(p.scale() * ratio);
        float k = scaled.scale() / p.scale();
        float w = r0.width() * k;
        float h = r0.height() * k;
        float nx = resizeCorner.fx() == 0 ? ox - w : ox;
        float ny = resizeCorner.fy() == 0 ? oy - h : oy;
        Rect to = new Rect(nx, ny, w, h);
        layout.put(scope, resizing, entry(resizing).withPlacement(PlacementResolver.offsetFor(scaled, to, targetRect(scaled))));
    }

    private Anchor cornerAt(Id id, float x, float y) {
        Rect r = rects().get(id);
        if (r == null) {
            return null;
        }
        r = PlacementResolver.clamp(r, screen());
        float view = viewScale() * space().factor();
        // A 16 x 16 GUI-pixel target around each drawn handle (section 9.13). A small card draws
        // no handles and keeps only the tight corner, so most of it still moves.
        boolean drawn = Math.min(r.width(), r.height()) * view >= 4 * HudEditorView.HANDLE;
        float reach = drawn ? Math.max(HANDLE, 8 / view) : HANDLE;
        for (Anchor a : new Anchor[] {Anchor.TOP_LEFT, Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, Anchor.BOTTOM_RIGHT}) {
            if (Math.abs(x - a.xIn(r)) <= reach && Math.abs(y - a.yIn(r)) <= reach) {
                return a;
            }
        }
        return null;
    }

    private List<Snapper.Candidate> snapCandidates() {
        List<Snapper.Candidate> out = new ArrayList<>();
        out.add(new Snapper.Candidate(Placement.Target.SCREEN, screen()));
        Set<Id> moving = startRects.keySet();
        // The parts of the game's HUD among them: a dragged part never snaps to itself or to a card that hangs on it.
        Set<VanillaElement> own = new HashSet<>();
        for (Id id : moving) {
            VanillaElement part = catalog.moves(id);
            if (part != null) {
                own.add(part);
            }
        }
        Map<Id, Rect> r = rects();
        for (Id id : widgets()) {
            // Only visible widgets that are not moving and do not follow a moving one. A part of the game's HUD
            // is a candidate as the game's element below, never as a widget.
            if (moving.contains(id) || !onCanvas(id) || dependsOnAny(id, moving) || catalog.moves(id) != null
                    || hangsOn(id, own)) {
                continue;
            }
            Rect rect = r.get(id);
            if (rect != null) {
                out.add(new Snapper.Candidate(new Placement.Target.Widget(id), rect));
            }
        }
        vanillaLayout().forEach((element, rect) -> {
            if (!own.contains(element)) {
                out.add(new Snapper.Candidate(new Placement.Target.Vanilla(element), rect));
            }
        });
        return out;
    }

    // ---- Keyboard -------------------------------------------------------------------------------

    /**
     * Arrow keys nudge by 1 (Shift: 10), +/- scale, Delete hides or shows, Ctrl+Z undoes, Ctrl+Y
     * or Ctrl+Shift+Z redoes, Ctrl+A selects all, Page Up and Page Down go
     * from card to card, Escape cancels a drag or clears the selection.
     */
    public boolean key(KeyEvent event) {
        float step = event.shift() ? 10 : 1;
        switch (event.key()) {
            case LEFT -> nudge(-step, 0);
            case RIGHT -> nudge(step, 0);
            case UP -> nudge(0, -step);
            case DOWN -> nudge(0, step);
            case PLUS -> scaleSelected(1 + SCALE_STEP);
            case MINUS -> scaleSelected(1 / (1 + SCALE_STEP));
            case DELETE -> toggleHidden();
            case PAGE_DOWN -> step(1);
            case PAGE_UP -> step(-1);
            case ESCAPE -> {
                if (mode != Mode.NONE) {
                    cancelDrag();
                } else {
                    selection.clear();
                }
            }
            case Z -> {
                if (!event.ctrl()) {
                    return false;
                }
                if (event.shift()) {
                    redo();
                } else {
                    undo();
                }
            }
            case Y -> {
                if (!event.ctrl()) {
                    return false;
                }
                redo();
            }
            case A -> {
                if (!event.ctrl()) {
                    return false;
                }
                selection.clear();
                for (Id id : widgets()) {
                    if (onCanvas(id)) {
                        selection.add(id);
                    }
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Ends a drag and puts everything back where it was. */
    public void cancelDrag() {
        if (mode == Mode.MOVE || mode == Mode.RESIZE) {
            rawBefore.forEach((id, entry) -> layout.put(scope, id, entry));
        }
        mode = Mode.NONE;
        marquee = null;
        guides = List.of();
        lastSnap = null;
        roots = List.of();
        clearDragState();
        release();
    }

    // ---- Commands (each one undoable) ----------------------------------------------------------

    public boolean undo() {
        cancelDrag();
        return history.undo(layout);
    }

    public boolean redo() {
        cancelDrag();
        return history.redo(layout);
    }

    /** Selects exactly these widgets. */
    public void select(Id... ids) {
        selection.clear();
        for (Id id : ids) {
            Id place = catalog.place(id);
            selection.add(place);
            if (catalog.turns(place).size() > 1) {
                faces.put(place, id);
                resolvedRevision = -1;
            }
        }
    }

    /** Selects the next or previous card on the canvas: the way to a single card without a mouse. */
    private void step(int by) {
        cancelDrag();
        List<Id> cards = widgets().stream().filter(this::onCanvas).toList();
        if (cards.isEmpty()) {
            return;
        }
        int at = selection.isEmpty() ? -1 : cards.indexOf(selection.iterator().next());
        select(cards.get(at < 0 ? by > 0 ? 0 : cards.size() - 1 : Math.floorMod(at + by, cards.size())));
    }

    public void nudge(float dx, float dy) {
        List<Id> movable = rootsOf(unlockedSelection());
        if (movable.isEmpty()) {
            return;
        }
        remember(movable);
        Map<Id, Placement> from = new LinkedHashMap<>();
        for (Id id : movable) {
            Placement p = entry(id).placement();
            Rect shown = startRects.get(id);
            Rect placed = raw.get(id);
            // A card that had made room moves from where it is drawn, not from its default spot.
            from.put(id, shown == null || placed == null || shown.equals(placed) ? p
                    : PlacementResolver.offsetFor(p, shown, targetRect(p)));
        }
        from.forEach((id, p) -> layout.put(scope, id,
                entry(id).withPlacement(p.withOffset(p.offsetX() + dx, p.offsetY() + dy))));
        commit("Nudge");
    }

    /** Multiplies each selected widget's scale, keeping its anchor point fixed. */
    public void scaleSelected(float factor) {
        List<Id> ids = unlockedSelection();
        if (ids.isEmpty()) {
            return;
        }
        remember(ids);
        for (Id id : ids) {
            Placement p = entry(id).placement();
            layout.put(scope, id, resized(id, p.scale() * factor));
        }
        commit("Scale");
    }

    /** Sets each selected widget's scale (1 is 100 %), keeping its anchor point fixed; the typed percent. */
    public void setScale(float scale) {
        List<Id> ids = unlockedSelection();
        if (ids.isEmpty()) {
            return;
        }
        remember(ids);
        for (Id id : ids) {
            layout.put(scope, id, resized(id, scale));
        }
        commit("Scale");
    }

    /** A size of its own for a card; a part of the game's HUD has never had another. */
    private WidgetLayout resized(Id id, float scale) {
        WidgetLayout entry = entry(id);
        return catalog.moves(id) != null ? entry.withPlacement(entry.placement().withScale(scale)) : entry.withSize(scale);
    }

    /** The size of every card the player did not size by hand (1 is 100 %). */
    public float cardScale() {
        return layout.cardScale();
    }

    /** One size for all cards; a card with its own size keeps it until it is reset. */
    public void setCardScale(float scale) {
        remember(List.of());
        float before = layout.cardScale();
        layout.setCardScale(scale);
        if (layout.cardScale() != before) {
            history.record(new EditHistory.Edit("Size of all cards", List.of(), new EditHistory.Size(before, layout.cardScale())));
        }
        clearDragState();
    }

    /** Whether the player changed this card in the edited scope, so that Reset has something to do. */
    public boolean changed(Id widget) {
        return placeCardsOf(List.of(widget)).stream().anyMatch(id -> layout.at(scope, id).isPresent());
    }

    /**
     * Lines up the selected widgets on one edge or centre of the selection's bounds, or of the
     * screen when only one widget is selected.
     */
    public void align(Edge edge) {
        List<Id> ids = rootsOf(unlockedSelection());
        if (ids.isEmpty()) {
            return;
        }
        Map<Id, Rect> r = rects();
        Rect bounds = selection.size() == 1 ? screen() : boundsOf(selection, r);
        Map<Id, Rect> to = new LinkedHashMap<>();
        for (Id id : ids) {
            Rect a = r.get(id);
            float x = a.x();
            float y = a.y();
            switch (edge) {
                case LEFT -> x = bounds.x();
                case CENTER_X -> x = bounds.centerX() - a.width() / 2;
                case RIGHT -> x = bounds.right() - a.width();
                case TOP -> y = bounds.y();
                case CENTER_Y -> y = bounds.centerY() - a.height() / 2;
                case BOTTOM -> y = bounds.bottom() - a.height();
            }
            to.put(id, a.withPosition(x, y));
        }
        moveTo(to, "Align");
    }

    /** Spaces three or more selected widgets evenly between the outer two, along one axis. */
    public void distribute(boolean horizontal) {
        List<Id> ids = rootsOf(unlockedSelection());
        if (ids.size() < 3) {
            return;
        }
        Map<Id, Rect> r = rects();
        ids.sort(Comparator.comparingDouble(id -> horizontal ? r.get(id).x() : r.get(id).y()));
        float total = 0;
        for (Id id : ids) {
            total += horizontal ? r.get(id).width() : r.get(id).height();
        }
        Rect first = r.get(ids.get(0));
        Rect last = r.get(ids.get(ids.size() - 1));
        float span = horizontal ? last.right() - first.x() : last.bottom() - first.y();
        float gap = (span - total) / (ids.size() - 1);
        float pos = horizontal ? first.x() : first.y();
        Map<Id, Rect> to = new LinkedHashMap<>();
        for (Id id : ids) {
            Rect a = r.get(id);
            to.put(id, horizontal ? a.withPosition(pos, a.y()) : a.withPosition(a.x(), pos));
            pos += (horizontal ? a.width() : a.height()) + gap;
        }
        moveTo(to, "Distribute");
    }

    /** Hides the selection, or shows it when every selected widget is hidden. */
    public void toggleHidden() {
        if (selection.isEmpty()) {
            return;
        }
        boolean allHidden = selection.stream().allMatch(this::off);
        Set<Id> cards = placeCards();
        remember(cards);
        for (Id id : cards) {
            layout.put(scope, id, entry(id).withHidden(!allHidden));
        }
        commit(allHidden ? "Show" : "Hide");
    }

    /** The selection with every card of a shared place, which is one card here: all of them go, or come back. */
    private Set<Id> placeCards() {
        return placeCardsOf(selection);
    }

    private Set<Id> placeCardsOf(java.util.Collection<Id> ids) {
        Set<Id> cards = new java.util.LinkedHashSet<>(ids);
        for (Id id : ids) {
            Id place = catalog.place(id);
            if (place.equals(CardPlaces.ACTIVITY)) {
                // Everything one can do on SkyBlock stands there: only what belongs to the card that is seen.
                Id group = catalog.group(id.equals(place) ? face(place) : id);
                catalog.turns(place).stream().filter(card -> catalog.group(card).equals(group)).forEach(cards::add);
            } else {
                cards.addAll(catalog.turns(place));
            }
        }
        return cards;
    }

    /** When a widget shows: the player's pick in the edited scope, else the widget's default. */
    public Show show(Id widget) {
        Show picked = entry(widget).show();
        return picked != null ? picked : catalog.defaultShow(widget);
    }

    /**
     * Switches the selection between Always and When active (design-language.md 9.11, "Show"):
     * to Always unless every selected widget already shows always.
     */
    public void toggleShow() {
        if (selection.isEmpty()) {
            return;
        }
        // Of cards that take turns the one in sight, which is also the one whose page shows this switch.
        List<Id> cards = selection.stream().map(this::face).toList();
        boolean allAlways = cards.stream().allMatch(id -> show(id) == Show.ALWAYS);
        Show next = allAlways ? Show.WHEN_ACTIVE : Show.ALWAYS;
        remember(cards);
        for (Id id : cards) {
            layout.put(scope, id, entry(id).withShow(next == catalog.defaultShow(id) ? null : next));
        }
        commit(next == Show.ALWAYS ? "Always show" : "Show when active");
    }

    /** The same switch for one card of the list, not the others at its place. */
    public void toggleShow(Id widget) {
        Show next = show(widget) == Show.ALWAYS ? Show.WHEN_ACTIVE : Show.ALWAYS;
        remember(List.of(widget));
        layout.put(scope, widget, entry(widget).withShow(next == catalog.defaultShow(widget) ? null : next));
        commit(next == Show.ALWAYS ? "Always show" : "Show when active");
    }

    /** Locks the selection against moves, or unlocks it when every selected widget is locked. */
    public void toggleLocked() {
        if (selection.isEmpty()) {
            return;
        }
        boolean allLocked = selection.stream().allMatch(id -> entry(id).locked());
        remember(selection);
        for (Id id : selection) {
            layout.put(scope, id, entry(id).withLocked(!allLocked));
        }
        commit(allLocked ? "Unlock" : "Lock");
    }

    /** The selected cards as they stand in the edited scope, to place on another island. */
    public Map<Id, WidgetLayout> copySelected() {
        Map<Id, WidgetLayout> cards = new LinkedHashMap<>();
        for (Id id : selection) {
            cards.put(id, entry(id));
        }
        return cards;
    }

    /** Places copied cards in the edited scope and selects them; every other card stays. */
    public void paste(Map<Id, WidgetLayout> cards) {
        remember(List.of()); // ends a drag that is still on
        // A card of another island is not there now and has no place here yet, but its entry counts.
        cards.keySet().forEach(id -> rawBefore.put(id, layout.at(scope, id).orElse(null)));
        cards.forEach((id, entry) -> layout.put(scope, id, entry));
        commit("Paste cards");
        List<Id> here = widgets();
        selection.clear();
        cards.keySet().stream().filter(here::contains).forEach(selection::add);
    }

    /**
     * Gives the selected cards the place and look they have here on every island: they become the
     * base entry and every island's own entry goes. One step to undo. The held layer stays as it is.
     *
     * @return how many cards were changed; 0 without a selection or while the held layer is edited
     */
    public int useEverywhere() {
        if (selection.isEmpty() || HeldLayer.is(scope)) {
            return 0;
        }
        remember(List.of()); // ends a drag that is still on
        List<EditHistory.Change> changes = new ArrayList<>();
        Set<Id> changed = new LinkedHashSet<>();
        for (Map.Entry<Id, WidgetLayout> card : copySelected().entrySet()) {
            Id id = card.getKey();
            replace(null, id, card.getValue(), changes);
            for (Id context : layout.overrides().keySet()) {
                if (!HeldLayer.is(context)) {
                    replace(context, id, null, changes);
                }
            }
            if (!changes.isEmpty() && changes.getLast().widget().equals(id)) {
                changed.add(id);
            }
        }
        if (!changes.isEmpty()) {
            history.record(new EditHistory.Edit("Every island", changes));
        }
        return changed.size();
    }

    private void replace(Id where, Id widget, WidgetLayout after, List<EditHistory.Change> changes) {
        WidgetLayout before = layout.at(where, widget).orElse(null);
        if (!Objects.equals(before, after)) {
            layout.put(where, widget, after);
            WidgetLayout stored = layout.at(where, widget).orElse(null); // without the size of all cards
            if (!Objects.equals(before, stored)) {
                changes.add(new EditHistory.Change(where, widget, before, stored));
            }
        }
    }

    /** Removes the selected widgets' entries at the edited scope, so they fall back to the base or default. */
    public void resetSelected() {
        if (selection.isEmpty()) {
            return;
        }
        Set<Id> cards = placeCards();
        remember(cards);
        for (Id id : cards) {
            layout.put(scope, id, null);
        }
        commit("Reset");
    }

    /** Removes every installed widget's entry at the edited scope. Entries of absent add-ons stay. */
    public void resetAll() {
        List<Id> ids = new ArrayList<>();
        for (Id id : widgets()) {
            if (layout.at(scope, id).isPresent()) {
                ids.add(id);
            }
        }
        remember(ids);
        for (Id id : ids) {
            layout.put(scope, id, null);
        }
        commit("Reset all");
    }

    /**
     * Puts {@code child} directly below {@code parent}, left edges aligned, so it follows the
     * parent. Refused (returns false) when that would make a cycle.
     */
    public boolean attachBelow(Id child, Id parent) {
        if (child.equals(parent) || dependsOn(parent, child) || catalog.moves(child) != null
                || catalog.moves(parent) != null) {
            return false;
        }
        remember(List.of(child));
        Placement p = entry(child).placement();
        layout.put(scope, child, entry(child).withPlacement(new Placement(new Placement.Target.Widget(parent),
                Anchor.BOTTOM_LEFT, Anchor.TOP_LEFT, 0, 0, p.scale())));
        commit("Attach");
        return true;
    }

    // ---- Helpers --------------------------------------------------------------------------------

    /** A feature switched off while the editor is open takes its cards along. */
    private void dropGone() {
        if (!selection.isEmpty()) {
            selection.retainAll(new HashSet<>(catalog.widgets()));
        }
    }

    private List<Id> unlockedSelection() {
        dropGone();
        List<Id> out = new ArrayList<>();
        for (Id id : selection) {
            if (!entry(id).locked()) {
                out.add(id);
            }
        }
        return out;
    }

    /** The widgets among {@code ids} whose placement does not follow another of them, or a moved part of the game's HUD. */
    private List<Id> rootsOf(List<Id> ids) {
        List<Id> out = new ArrayList<>();
        Set<VanillaElement> parts = new HashSet<>();
        for (Id id : ids) {
            VanillaElement part = catalog.moves(id);
            // A part that is switched off, or a row of the held layer, leaves the game's part and its cards where they are.
            if (part != null && !entry(id).hidden() && !HeldLayer.is(scope)) {
                parts.add(part);
            }
        }
        for (Id id : ids) {
            Set<Id> others = new HashSet<>(ids);
            others.remove(id);
            if (!dependsOnAny(id, others) && (catalog.moves(id) != null || !hangsOn(id, parts))) {
                out.add(id);
            }
        }
        return out;
    }

    /** Whether {@code id}'s placement chain passes through {@code other}. */
    private boolean dependsOn(Id id, Id other) {
        return dependsOnAny(id, Set.of(other));
    }

    private boolean dependsOnAny(Id id, Set<Id> others) {
        Set<Id> seen = new HashSet<>();
        Id at = id;
        List<Id> known = catalog.widgets();
        while (seen.add(at)) {
            // A card placed under a card whose feature is off (Heart of the Forest under Wood):
            // the chain ends there instead of asking the runtime for a widget it does not have.
            if (!known.contains(at) && !standIns.containsKey(at)) {
                return false;
            }
            if (!(placementOf(at).target() instanceof Placement.Target.Widget w)) {
                return false;
            }
            if (others.contains(w.id())) {
                return true;
            }
            if (!known.contains(w.id()) && !standIns.containsKey(w.id())) {
                // Placed below a widget that is not installed now (its feature is off): the chain ends.
                return false;
            }
            at = w.id();
        }
        return false;
    }

    /** Whether a card's placement chain ends at one of these parts of the game's HUD. */
    private boolean hangsOn(Id id, Set<VanillaElement> parts) {
        if (parts.isEmpty()) {
            return false;
        }
        Set<Id> seen = new HashSet<>();
        List<Id> known = catalog.widgets();
        Id at = id;
        while (seen.add(at) && (known.contains(at) || standIns.containsKey(at))) {
            Placement.Target target = placementOf(at).target();
            if (target instanceof Placement.Target.Vanilla v) {
                return parts.contains(v.element());
            }
            if (!(target instanceof Placement.Target.Widget w)) {
                return false;
            }
            at = w.id();
        }
        return false;
    }

    private Rect targetRect(Placement p) {
        return switch (p.target()) {
            case Placement.Target.Screen s -> screen();
            case Placement.Target.Widget w -> rects().getOrDefault(w.id(), screen());
            case Placement.Target.Vanilla v -> vanillaLayout().getOrDefault(v.element(), screen());
        };
    }

    private static Rect boundsOf(Set<Id> ids, Map<Id, Rect> r) {
        Rect out = null;
        for (Id id : ids) {
            Rect a = r.get(id);
            if (a != null) {
                out = out == null ? a : out.union(a);
            }
        }
        return out == null ? Rect.EMPTY : out;
    }

    private void moveTo(Map<Id, Rect> to, String name) {
        remember(to.keySet());
        for (Map.Entry<Id, Rect> e : to.entrySet()) {
            Placement p = entry(e.getKey()).placement();
            layout.put(scope, e.getKey(), entry(e.getKey()).withPlacement(
                    PlacementResolver.offsetFor(p, e.getValue(), targetRect(p))));
        }
        commit(name);
    }

    private void remember(Iterable<Id> ids) {
        if (mode == Mode.MOVE || mode == Mode.RESIZE) {
            finishDrag(); // the wheel or a key while the button is still down: two edits, not half of each
        }
        clearDragState();
        Map<Id, Rect> r = rects();
        for (Id id : ids) {
            rawBefore.put(id, layout.at(scope, id).orElse(null));
            startPlacements.put(id, entry(id).placement());
            Rect rect = r.get(id);
            if (rect != null) {
                startRects.put(id, rect);
            }
        }
    }

    private void commit(String name) {
        List<EditHistory.Change> changes = new ArrayList<>();
        rawBefore.forEach((id, before) -> {
            WidgetLayout after = layout.at(scope, id).orElse(null);
            if (!Objects.equals(before, after)) {
                changes.add(new EditHistory.Change(scope, id, before, after));
            }
        });
        history.record(new EditHistory.Edit(name, changes));
        clearDragState();
    }

    private void clearDragState() {
        rawBefore.clear();
        startRects.clear();
        startPlacements.clear();
        resizing = null;
        resizeCorner = null;
    }
}
