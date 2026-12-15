package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.hud.AutoAnchor;
import io.github.maltenn.skyblockultimate.core.hud.EditHistory;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.PlacementResolver;
import io.github.maltenn.skyblockultimate.core.hud.ScreenProfile;
import io.github.maltenn.skyblockultimate.core.hud.Snapper;
import io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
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

    private Id scope;
    private Id currentContext;
    private TextMeasurer measurer;
    private float guiWidth = 1;
    private float guiHeight = 1;
    private float guiScale = 1;
    private Map<VanillaElement, Rect> vanillaGui = Map.of();
    private ScreenProfile preview;
    private boolean snapping = true;
    private float grid;

    private Map<Id, Rect> rects = Map.of();
    private Set<Id> offCanvas = Set.of();
    private Set<Id> collapsedNow = Set.of();
    private int resolvedRevision = -1;
    private boolean screenChanged = true;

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

    public Id scope() {
        return scope;
    }

    /** The context the player is in now, so the editor can warn when editing another one. */
    public void setCurrentContext(Id value) {
        currentContext = value;
    }

    /** True when edits apply to a context the player is not in right now. */
    public boolean editingElsewhere() {
        return scope != null && !scope.equals(currentContext);
    }

    /** Measures widget names for the collapsed cards; without one, names are estimated. */
    public void setMeasurer(TextMeasurer value) {
        measurer = value;
        screenChanged = true;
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
        return layout.effective(widget, scope).orElseGet(() -> catalog.defaultLayout(widget));
    }

    /**
     * Every widget's rectangle in layout space, as placed (not clamped). A widget that is not on
     * the canvas has a zero-size rectangle at its anchor; a collapsed one is its name's size.
     */
    public Map<Id, Rect> rects() {
        Set<Id> off = new HashSet<>();
        Set<Id> folded = new HashSet<>();
        for (Id id : catalog.widgets()) {
            if (!onCanvas(id)) {
                off.add(id);
            } else if (collapsed(id)) {
                folded.add(id);
            }
        }
        if (resolvedRevision != layout.revision() || screenChanged || !off.equals(offCanvas)
                || !folded.equals(collapsedNow)) {
            Map<Id, Size> sizes = new LinkedHashMap<>();
            for (Id id : catalog.widgets()) {
                sizes.put(id, folded.contains(id) ? collapsedSize(id) : catalog.previewSize(id));
            }
            rects = PlacementResolver.resolve(id -> entry(id).placement(), sizes, off, screen(), vanillaLayout());
            resolvedRevision = layout.revision();
            screenChanged = false;
            offCanvas = off;
            collapsedNow = folded;
        }
        return rects;
    }

    /**
     * Whether a widget is drawn on the canvas (round 3: an organised editor). Every card the
     * player has not hidden is, and a hidden one while it is selected (picked in the widget list),
     * so it can be placed. The other hidden cards live in the widget list only.
     */
    public boolean onCanvas(Id widget) {
        return !entry(widget).hidden() || selection.contains(widget);
    }

    /**
     * Whether a card on the canvas is drawn collapsed to its name: it shows nothing on the HUD
     * right now (another island, no data yet) and is not selected. Selecting it shows its preview
     * at full size.
     */
    public boolean collapsed(Id widget) {
        return !catalog.live(widget) && !selection.contains(widget);
    }

    /**
     * Collapsed cards left off the canvas because they would sit on another card (several island
     * cards share one place): the canvas never shows overlapping cards that are not on the HUD.
     * They stay in the widget list.
     */
    public Set<Id> crowded() {
        Map<Id, Rect> r = rects();
        Rect screen = screen();
        List<Rect> taken = new ArrayList<>();
        List<Id> folded = new ArrayList<>();
        for (Id id : catalog.widgets()) {
            if (!onCanvas(id) || r.get(id) == null) {
                continue;
            }
            if (collapsed(id)) {
                folded.add(id);
            } else {
                taken.add(PlacementResolver.clamp(r.get(id), screen));
            }
        }
        Set<Id> out = new HashSet<>();
        for (Id id : folded) {
            Rect c = PlacementResolver.clamp(r.get(id), screen);
            if (taken.stream().anyMatch(c::intersects)) {
                out.add(id);
            } else {
                taken.add(c);
            }
        }
        return out;
    }

    /** Padding, line and minimum width of a collapsed card, in layout pixels. */
    public static final float COLLAPSED_PAD_X = 6;
    public static final float COLLAPSED_HEIGHT = 15;
    static final float COLLAPSED_MIN_WIDTH = 40;

    /** The size of a collapsed card: one line with the widget's name. */
    public Size collapsedSize(Id widget) {
        String name = catalog.name(widget);
        float text = measurer != null ? measurer.width(name, TextStyle.BODY) : name.length() * 5f;
        return new Size(Math.max(COLLAPSED_MIN_WIDTH, (float) Math.ceil(text) + 2 * COLLAPSED_PAD_X), COLLAPSED_HEIGHT);
    }

    /** Vanilla HUD elements in edited layout space. Not available during resolution preview. */
    public Map<VanillaElement, Rect> vanillaLayout() {
        if (preview != null) {
            return Map.of();
        }
        Map<VanillaElement, Rect> out = new EnumMap<>(VanillaElement.class);
        HudSpace space = space();
        vanillaGui.forEach((k, v) -> out.put(k, space.toLayout(v)));
        return out;
    }

    public Set<Id> selection() {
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
        Set<Id> crowded = crowded();
        for (Id id : catalog.widgets()) {
            if (onCanvas(id) && !crowded.contains(id)) {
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
        List<Id> order = catalog.widgets();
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
        return r != null && onCanvas(id) && !(collapsed(id) && crowded().contains(id)) && PlacementResolver.clamp(r, screen()).contains(x, y);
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
        Map<Id, Rect> r = rects();
        for (Id id : moving) {
            startRects.put(id, r.get(id));
        }
        roots = movingRoots;
        mode = Mode.MOVE;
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
                for (Id id : catalog.widgets()) {
                    Rect r = rects().get(id);
                    if (r != null && r.intersects(marquee)) {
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
        if (lastSnap != null && roots.size() == 1) {
            attach = lastSnap.attachment(startPlacements.get(roots.get(0)).scale());
        }
        Map<Id, Rect> now = rects();
        for (Id id : roots) {
            Rect at = now.get(id);
            Placement p = entry(id).placement();
            Placement next;
            if (attach != null) {
                next = PlacementResolver.offsetFor(attach, at, targetRect(attach));
            } else if (at.equals(startRects.get(id))) {
                next = startPlacements.get(id);
            } else {
                // Dropped freely: anchor to the screen, which also detaches it from a parent.
                next = AutoAnchor.placementFor(at, screen(), p.scale());
            }
            layout.put(scope, id, entry(id).withPlacement(next));
        }
        commit(attach != null ? "Attach" : "Move");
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
        Map<Id, Rect> r = rects();
        for (Id id : catalog.widgets()) {
            // Only visible widgets that are not moving and do not follow a moving one.
            if (moving.contains(id) || entry(id).hidden() || dependsOnAny(id, moving)) {
                continue;
            }
            Rect rect = r.get(id);
            if (rect != null) {
                out.add(new Snapper.Candidate(new Placement.Target.Widget(id), rect));
            }
        }
        vanillaLayout().forEach((element, rect) ->
                out.add(new Snapper.Candidate(new Placement.Target.Vanilla(element), rect)));
        return out;
    }

    // ---- Keyboard -------------------------------------------------------------------------------

    /**
     * Arrow keys nudge by 1 (Shift: 10), +/- scale, Delete hides or shows, Ctrl+Z undoes, Ctrl+Y
     * or Ctrl+Shift+Z redoes, Ctrl+A selects all, Escape cancels a drag or clears the selection.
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
                for (Id id : catalog.widgets()) {
                    if (!entry(id).hidden()) {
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
        selection.addAll(List.of(ids));
    }

    public void nudge(float dx, float dy) {
        List<Id> movable = rootsOf(unlockedSelection());
        if (movable.isEmpty()) {
            return;
        }
        remember(movable);
        for (Id id : movable) {
            Placement p = entry(id).placement();
            layout.put(scope, id, entry(id).withPlacement(p.withOffset(p.offsetX() + dx, p.offsetY() + dy)));
        }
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
            layout.put(scope, id, entry(id).withPlacement(p.withScale(p.scale() * factor)));
        }
        commit("Scale");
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

    /** Centres the selection horizontally on the screen, keeping the widgets' spacing. */
    public void centerHorizontally() {
        List<Id> ids = rootsOf(unlockedSelection());
        if (ids.isEmpty()) {
            return;
        }
        Map<Id, Rect> r = rects();
        float dx = screen().centerX() - boundsOf(selection, r).centerX();
        Map<Id, Rect> to = new LinkedHashMap<>();
        for (Id id : ids) {
            to.put(id, r.get(id).translate(dx, 0));
        }
        moveTo(to, "Center");
    }

    /** Hides the selection, or shows it when every selected widget is hidden. */
    public void toggleHidden() {
        if (selection.isEmpty()) {
            return;
        }
        boolean allHidden = selection.stream().allMatch(id -> entry(id).hidden());
        remember(selection);
        for (Id id : selection) {
            layout.put(scope, id, entry(id).withHidden(!allHidden));
        }
        commit(allHidden ? "Show" : "Hide");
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
        boolean allAlways = selection.stream().allMatch(id -> show(id) == Show.ALWAYS);
        Show next = allAlways ? Show.WHEN_ACTIVE : Show.ALWAYS;
        remember(selection);
        for (Id id : selection) {
            layout.put(scope, id, entry(id).withShow(next == catalog.defaultShow(id) ? null : next));
        }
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

    /** Removes the selected widgets' entries at the edited scope, so they fall back to the base or default. */
    public void resetSelected() {
        if (selection.isEmpty()) {
            return;
        }
        remember(selection);
        for (Id id : selection) {
            layout.put(scope, id, null);
        }
        commit("Reset");
    }

    /** Removes every installed widget's entry at the edited scope. Entries of absent add-ons stay. */
    public void resetAll() {
        List<Id> ids = new ArrayList<>();
        for (Id id : catalog.widgets()) {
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
        if (child.equals(parent) || dependsOn(parent, child)) {
            return false;
        }
        remember(List.of(child));
        Placement p = entry(child).placement();
        layout.put(scope, child, entry(child).withPlacement(new Placement(new Placement.Target.Widget(parent),
                Anchor.BOTTOM_LEFT, Anchor.TOP_LEFT, 0, 0, p.scale())));
        commit("Attach");
        return true;
    }

    /** Places the selected widgets against the screen again, where they are now. */
    public void detachSelected() {
        List<Id> ids = new ArrayList<>();
        for (Id id : selection) {
            if (!(entry(id).placement().target() instanceof Placement.Target.Screen)) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        Map<Id, Rect> r = rects();
        remember(ids);
        for (Id id : ids) {
            layout.put(scope, id, entry(id).withPlacement(
                    AutoAnchor.placementFor(r.get(id), screen(), entry(id).placement().scale())));
        }
        commit("Detach");
    }

    // ---- Helpers --------------------------------------------------------------------------------

    private List<Id> unlockedSelection() {
        List<Id> out = new ArrayList<>();
        for (Id id : selection) {
            if (!entry(id).locked()) {
                out.add(id);
            }
        }
        return out;
    }

    /** The widgets among {@code ids} whose placement does not follow another of them. */
    private List<Id> rootsOf(List<Id> ids) {
        List<Id> out = new ArrayList<>();
        for (Id id : ids) {
            Set<Id> others = new HashSet<>(ids);
            others.remove(id);
            if (!dependsOnAny(id, others)) {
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
        while (seen.add(at)) {
            if (!(entry(at).placement().target() instanceof Placement.Target.Widget w)) {
                return false;
            }
            if (others.contains(w.id())) {
                return true;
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
