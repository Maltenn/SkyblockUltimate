package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Tween;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The live HUD: implements the {@link Hud} service and the editor's {@link WidgetCatalog}.
 *
 * <p>Cost model (docs/architecture.md section 18.1): a widget's content function runs only when a
 * value it read last time changed. Its element tree is then laid out and recorded into a draw
 * list once. Placements are resolved only when a widget's size, the layout, the screen or the
 * context changed. A frame with nothing changed replays the cached draw lists and allocates
 * nothing.
 *
 * <p>Motion (design-language.md section 7): with a clock, a widget that appears fades in over
 * {@code duration} (120 ms), one that disappears fades out over {@code duration_exit} (80 ms),
 * both in place (no rise, no sink), and a widget whose place changes (a stack closing a gap)
 * glides there over {@code duration_slow} (160 ms). All of it replays the same cached draw lists through an
 * {@link AlphaPainter}; nothing is recorded again. Without a clock, or with reduced motion,
 * everything is instant.
 *
 * <p>A widget whose content function throws is reported to the error sink by the widget's id and
 * shown as empty until one of its values changes again; it never takes down the HUD.
 */
public final class HudRuntime implements Hud, WidgetCatalog {
    private final Values values;
    private final HudLayout layout;
    private final ElementLayout elementLayout;
    /** The editor's layout: every card line shown, none folded (design-language.md 9.11). */
    private final ElementLayout previewLayout;
    private final ErrorSink errors;
    private final ClientThread clientThread;
    private final Map<Id, Slot> slots = new LinkedHashMap<>();
    private final List<Slot> order = new ArrayList<>();
    private Theme theme;

    private boolean placementsDirty = true;
    private int layoutRevision = -1;
    private HudSpace lastSpace;
    private Id lastContext;
    private Map<VanillaElement, Rect> lastVanilla = Map.of();
    private long builds;
    private final AnimationClock clock;
    private final AlphaPainter fader = new AlphaPainter();

    /** Enter: ease-out (CSS cubic-bezier(.2, .8, .2, 1)). */
    public static final Easing ENTER = Easing.cubicBezier(.2f, .8f, .2f, 1);
    /** Exit: accelerates away (cubic-bezier(.4, 0, 1, 1)). */
    public static final Easing EXIT = Easing.cubicBezier(.4f, 0, 1, 1);
    /** Moving to a new place: the same ease-out as entering. */
    public static final Easing GLIDE = ENTER;

    public HudRuntime(Values values, HudLayout layout, TextMeasurer measurer, Theme theme, ErrorSink errors,
                      ClientThread clientThread) {
        this(values, layout, measurer, theme, errors, clientThread, null);
    }

    /**
     * @param clock UI time for the HUD's motion, advanced by the caller once per frame before
     *     {@link #frame}; {@code null} for no motion
     */
    public HudRuntime(Values values, HudLayout layout, TextMeasurer measurer, Theme theme, ErrorSink errors,
                      ClientThread clientThread, AnimationClock clock) {
        this.clock = clock;
        this.values = Objects.requireNonNull(values);
        this.layout = Objects.requireNonNull(layout);
        this.elementLayout = new ElementLayout(measurer, io.github.maltenn.skyblockultimate.api.ui.Ui.MAX_ROWS);
        this.previewLayout = new ElementLayout(measurer);
        this.theme = Objects.requireNonNull(theme);
        this.errors = Objects.requireNonNull(errors);
        this.clientThread = Objects.requireNonNull(clientThread);
    }

    @Override
    public Subscription add(HudWidget widget) {
        clientThread.check("Hud.add");
        if (slots.containsKey(widget.id())) {
            throw new IllegalStateException("HUD widget " + widget.id() + " is already shown");
        }
        Slot slot = new Slot(widget);
        slots.put(widget.id(), slot);
        order.add(slot);
        placementsDirty = true;
        return () -> {
            clientThread.check("Hud widget close");
            if (slots.remove(widget.id(), slot)) {
                order.remove(slot);
                slot.dropDependencies();
                placementsDirty = true;
            }
        };
    }

    /** Changes the theme; every widget records its draw list again. */
    public void setTheme(Theme value) {
        theme = Objects.requireNonNull(value);
        for (Slot slot : order) {
            slot.dirty = true;
            slot.previewDirty = true;
        }
    }

    public Theme theme() {
        return theme;
    }

    public HudLayout layout() {
        return layout;
    }

    /** How many times content functions have run, for tests and the profiler. */
    public long builds() {
        return builds;
    }

    /**
     * Draws the HUD. Call once per frame from the platform's HUD layer.
     *
     * @param space the screen and scale, from {@link HudSpace#of}
     * @param vanillaGui where the vanilla HUD elements are this frame, in GUI pixels
     * @param context the current layout context (island and so on), or {@code null}
     */
    public void frame(Painter painter, HudSpace space, Map<VanillaElement, Rect> vanillaGui, Id context) {
        for (int i = 0; i < order.size(); i++) {
            Slot slot = order.get(i);
            if (slot.dirty) {
                slot.rebuild(context);
            }
        }
        if (placementsDirty || layoutRevision != layout.revision() || !space.equals(lastSpace)
                || !Objects.equals(context, lastContext) || !vanillaGui.equals(lastVanilla)) {
            resolve(space, vanillaGui, context);
        }
        for (int i = 0; i < order.size(); i++) {
            Slot slot = order.get(i);
            if (clock == null) {
                if (!slot.visible || slot.drawList.isEmpty()) {
                    continue;
                }
                painter.pushTransform(space.toGui(slot.drawX), space.toGui(slot.drawY), space.factor() * slot.scale);
                slot.drawList.replay(painter);
                painter.popTransform();
            } else {
                animated(slot, painter, space);
            }
        }
    }

    /** Draws one widget with its enter, exit and glide motion. */
    private void animated(Slot slot, Painter painter, HudSpace space) {
        boolean want = slot.visible && !slot.drawList.isEmpty();
        if (slot.presence == null) {
            slot.presence = new Tween(clock, 0);
            slot.glideX = new Tween(clock, slot.drawX);
            slot.glideY = new Tween(clock, slot.drawY);
        }
        if (want != slot.shown) {
            slot.shown = want;
            if (want && slot.presence.value() <= 0) {
                // Appearing from nothing: start where it belongs, no glide from an old place.
                slot.glideX.set(slot.drawX);
                slot.glideY.set(slot.drawY);
            }
            slot.presence.animateTo(want ? 1 : 0, theme.number(want ? ThemeTokens.DURATION : ThemeTokens.DURATION_EXIT, 0),
                    want ? ENTER : EXIT);
        }
        float p = slot.presence.value();
        if (p <= 0) {
            return;
        }
        if (want) {
            double glide = theme.number(ThemeTokens.DURATION_SLOW, 0);
            slot.glideX.animateTo(slot.drawX, glide, GLIDE);
            slot.glideY.animateTo(slot.drawY, glide, GLIDE);
        }
        DrawList list = !slot.drawList.isEmpty() ? slot.drawList : slot.ghostList;
        if (list.isEmpty()) {
            return;
        }
        Painter target = p >= 1 ? painter : fader.wrap(painter, p);
        target.pushTransform(space.toGui(slot.glideX.value()), space.toGui(slot.glideY.value()),
                space.factor() * slot.scale);
        list.replay(target);
        target.popTransform();
    }

    /** True while any widget is still moving or fading, so a caller can keep drawing. */
    public boolean animating() {
        if (clock == null) {
            return false;
        }
        for (Slot slot : order) {
            if (slot.presence != null && (!slot.presence.isDone() || !slot.glideX.isDone() || !slot.glideY.isDone())) {
                return true;
            }
        }
        return false;
    }

    private void resolve(HudSpace space, Map<VanillaElement, Rect> vanillaGui, Id context) {
        layoutRevision = layout.revision();
        lastSpace = space;
        lastContext = context;
        lastVanilla = vanillaGui.isEmpty() ? Map.of() : Map.copyOf(vanillaGui);
        placementsDirty = false;
        Map<Id, Size> sizes = new HashMap<>();
        Set<Id> hidden = new HashSet<>();
        Map<Id, WidgetLayout> entries = new HashMap<>();
        for (Slot slot : order) {
            WidgetLayout entry = entryFor(slot.widget, context);
            entries.put(slot.widget.id(), entry);
            if (!entry.style().equals(slot.style)) {
                slot.style = entry.style();
                slot.rebuild(context);
            }
            sizes.put(slot.widget.id(), slot.size);
            if (entry.hidden() || slot.size.width() == 0 || slot.size.height() == 0) {
                hidden.add(slot.widget.id());
            }
        }
        stretchStacks(entries, hidden, sizes);
        Map<VanillaElement, Rect> vanilla = new HashMap<>();
        vanillaGui.forEach((k, v) -> vanilla.put(k, space.toLayout(v)));
        Rect screen = space.screen();
        Map<Id, Rect> rects = PlacementResolver.resolve(id -> entries.get(id).placement(), sizes, hidden, screen, vanilla);
        for (Slot slot : order) {
            Id id = slot.widget.id();
            Rect clamped = PlacementResolver.clamp(rects.get(id), screen);
            slot.visible = !hidden.contains(id);
            slot.drawX = clamped.x();
            slot.drawY = clamped.y();
            slot.scale = entries.get(id).placement().scale();
        }
    }

    /**
     * Cards stacked on each other (one placed straight above or below another at the same
     * horizontal anchor and scale) take the widest card's width, so a stack has one straight edge
     * (design-language.md 9.11). Narrower cards are recorded again at that width; their content is
     * not rebuilt.
     */
    private void stretchStacks(Map<Id, WidgetLayout> entries, Set<Id> hidden, Map<Id, Size> sizes) {
        Map<Id, Id> parent = new HashMap<>();
        for (Slot slot : order) {
            Id id = slot.widget.id();
            Placement p = entries.get(id).placement();
            if (!hidden.contains(id) && p.target() instanceof Placement.Target.Widget(Id above)
                    && slots.containsKey(above) && !hidden.contains(above) && stacked(p)
                    && p.scale() == entries.get(above).placement().scale()) {
                parent.put(id, above);
            }
        }
        Map<Id, Float> widest = new HashMap<>();
        Map<Id, Integer> members = new HashMap<>();
        Map<Id, Id> roots = new HashMap<>();
        for (Slot slot : order) {
            Id id = slot.widget.id();
            if (hidden.contains(id)) {
                continue;
            }
            Id root = id;
            for (int guard = 0; parent.containsKey(root) && guard < order.size(); guard++) {
                root = parent.get(root);
            }
            roots.put(id, root);
            widest.merge(root, slot.natural.width(), Math::max);
            members.merge(root, 1, Integer::sum);
        }
        for (Slot slot : order) {
            Id id = slot.widget.id();
            Id root = roots.get(id);
            float want = root != null && members.get(root) > 1 ? widest.get(root) : 0;
            if (want != slot.stretch) {
                slot.stretch = want;
                slot.restretch();
                sizes.put(id, slot.size);
            }
        }
    }

    /** Placed straight above or below its target, sharing the horizontal anchor with no sideways offset. */
    private static boolean stacked(Placement p) {
        boolean vertical = p.at().fy() == 1 && p.self().fy() == 0 || p.at().fy() == 0 && p.self().fy() == 1;
        return vertical && p.at().fx() == p.self().fx() && p.offsetX() == 0;
    }

    private WidgetLayout entryFor(HudWidget widget, Id context) {
        return layout.effective(widget.id(), context).orElseGet(() -> WidgetLayout.of(widget.defaultPlacement()));
    }

    /** Applies the user's style changes on top of the widget's own element tree. */
    static Element styled(Element content, WidgetStyle style) {
        if (style.isEmpty() || content instanceof Element.Empty) {
            return content;
        }
        Element element = style.shadow() == null ? content : withShadow(content, style);
        if (style.background() == null && style.padding() == null && style.radius() == null) {
            return element;
        }
        float pad = style.padding() != null ? style.padding() : 0;
        BoxStyle box = new BoxStyle(style.background(), null, 0, style.radius() != null ? style.radius() : 0,
                Insets.all(pad), 0, 0);
        return new Element.Box(element, box);
    }

    private static Element withShadow(Element e, WidgetStyle style) {
        return switch (e) {
            case Element.Text t -> t.withShadow(style.shadow());
            case Element.Box b -> new Element.Box(withShadow(b.child(), style), b.style());
            case Element.Flex f -> new Element.Flex(withShadow(f.child(), style), f.weight());
            case Element.Flow f -> new Element.Flow(f.horizontal(),
                    f.children().stream().map(c -> withShadow(c, style)).toList(), f.gap(), f.cross());
            case Element.Stack s -> new Element.Stack(
                    s.children().stream().map(c -> withShadow(c, style)).toList(), s.alignment());
            default -> e;
        };
    }

    // ---- WidgetCatalog (for the editor) ---------------------------------------------------------

    @Override
    public List<Id> widgets() {
        List<Id> out = new ArrayList<>(order.size());
        for (Slot slot : order) {
            out.add(slot.widget.id());
        }
        return out;
    }

    @Override
    public Placement defaultPlacement(Id widget) {
        return slot(widget).widget.defaultPlacement();
    }

    @Override
    public Size previewSize(Id widget) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        return slot.previewSize;
    }

    @Override
    public void paintPreview(Id widget, DrawList out) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        out.append(slot.previewList);
    }

    @Override
    public String name(Id widget) {
        return slot(widget).widget.name();
    }

    /** Live while the widget has content to show in this context (it is drawn on the HUD). */
    @Override
    public boolean live(Id widget) {
        Slot slot = slot(widget);
        return slot.visible && !slot.drawList.isEmpty();
    }

    @Override
    public Id settingsLink(Id widget) {
        return slot(widget).widget.settings();
    }

    private Slot slot(Id widget) {
        Slot slot = slots.get(widget);
        if (slot == null) {
            throw new IllegalArgumentException("no HUD widget " + widget);
        }
        return slot;
    }

    // ---- Per-widget retained state --------------------------------------------------------------

    private final class Slot {
        final HudWidget widget;
        DrawList drawList = new DrawList();
        /** The content before the last rebuild, drawn while a widget that became empty fades out. */
        DrawList ghostList = new DrawList();
        Tween presence;
        Tween glideX;
        Tween glideY;
        boolean shown;
        final DrawList previewList = new DrawList();
        final Map<Id, Subscription> dependencies = new HashMap<>();
        WidgetStyle style = WidgetStyle.NONE;
        Size size = Size.ZERO;
        Size previewSize = Size.ZERO;
        /** The size the content wants on its own, before a stack stretches it. */
        Size natural = Size.ZERO;
        /** The width its stack gives it (the stack's widest card), or 0 alone. */
        float stretch;
        /** The last content, recorded again when the stack width changes. */
        Element content = Element.EMPTY;
        boolean dirty = true;
        boolean previewDirty = true;
        boolean visible;
        float drawX;
        float drawY;
        float scale = 1;

        Slot(HudWidget widget) {
            this.widget = widget;
        }

        void rebuild(Id context) {
            dirty = false;
            builds++;
            Set<Id> read = new HashSet<>();
            ValueReader tracking = new ValueReader() {
                @Override
                public <T> Optional<T> get(ValueKey<T> key) {
                    read.add(key.id());
                    return values.get(key);
                }

                @Override
                public Optional<Object> get(Id id) {
                    read.add(id);
                    return values.get(id);
                }
            };
            Element element;
            try {
                element = widget.content().apply(tracking);
                if (element == null) {
                    element = Element.EMPTY;
                }
            } catch (RuntimeException e) {
                errors.report(widget.id(), "building HUD widget", e);
                element = Element.EMPTY;
            }
            updateDependencies(read);
            Size before = natural;
            if (clock != null && !drawList.isEmpty()) {
                DrawList swap = ghostList;
                ghostList = drawList;
                drawList = swap;
            }
            content = styled(element, style);
            record(drawList);
            if (!natural.equals(before)) {
                placementsDirty = true;
            }
        }

        void rebuildPreview() {
            previewDirty = false;
            Element element;
            try {
                element = widget.content().apply(widget.previewReader());
            } catch (RuntimeException e) {
                errors.report(widget.id(), "building HUD widget preview", e);
                element = null;
            }
            if (element == null || element instanceof Element.Empty) {
                // Something must be grabbable in the editor even without preview values.
                element = Element.panel(Element.text(widget.name()));
            }
            previewList.clear();
            LayoutNode node = previewLayout.layout(styled(element, style), Constraints.UNBOUNDED);
            previewLayout.paint(node, 0, 0, theme, previewList);
            previewSize = new Size(node.width(), node.height());
        }

        /** Records the content again at the stack's width, without rebuilding it. */
        void restretch() {
            record(drawList);
        }

        /** Lays out the content, at least {@link #stretch} wide, into a draw list; sets natural and size. */
        private void record(DrawList out) {
            out.clear();
            LayoutNode node = elementLayout.layout(content, Constraints.UNBOUNDED);
            natural = new Size(node.width(), node.height());
            if (stretch > node.width() && !(content instanceof Element.Empty)) {
                node = elementLayout.layout(content, new Constraints(stretch, Float.POSITIVE_INFINITY, 0,
                        Float.POSITIVE_INFINITY));
            }
            elementLayout.paint(node, 0, 0, theme, out);
            size = new Size(node.width(), node.height());
        }

        private void updateDependencies(Set<Id> ids) {
            for (Id id : ids) {
                if (!dependencies.containsKey(id)) {
                    dependencies.put(id, values.observe(id, v -> {
                        dirty = true;
                    }));
                }
            }
            dependencies.entrySet().removeIf(e -> {
                if (!ids.contains(e.getKey())) {
                    e.getValue().close();
                    return true;
                }
                return false;
            });
        }

        void dropDependencies() {
            dependencies.values().forEach(Subscription::close);
            dependencies.clear();
        }
    }
}
