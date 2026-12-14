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
 * <p>Motion (docs/design-system.md): with a clock, a widget that appears fades in while rising
 * 4 pixels, one that disappears fades out while sinking 2, and a widget whose place changes
 * (a stack closing a gap) glides there. All of it replays the same cached draw lists through an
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

    /** Enter: fast start, long gentle settle (CSS cubic-bezier(.16, 1, .3, 1)). */
    public static final Easing ENTER = Easing.cubicBezier(.16f, 1, .3f, 1);
    /** Exit: accelerates away (cubic-bezier(.4, 0, 1, 1)). */
    public static final Easing EXIT = Easing.cubicBezier(.4f, 0, 1, 1);
    /** Moving to a new place (cubic-bezier(.22, 1, .36, 1)). */
    public static final Easing GLIDE = Easing.cubicBezier(.22f, 1, .36f, 1);
    /** How far a widget rises while it fades in, and sinks while it fades out, in GUI pixels. */
    public static final float ENTER_RISE = 4;
    public static final float EXIT_FALL = 2;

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
        this.elementLayout = new ElementLayout(measurer);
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
            slot.presence.animateTo(want ? 1 : 0, theme.number(want ? ThemeTokens.DURATION : ThemeTokens.DURATION_FAST, 0),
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
        float lift = want ? (1 - p) * ENTER_RISE : (1 - p) * EXIT_FALL;
        Painter target = p >= 1 ? painter : fader.wrap(painter, p);
        target.pushTransform(space.toGui(slot.glideX.value()), space.toGui(slot.glideY.value() + lift),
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
            Size before = size;
            if (clock != null && !drawList.isEmpty()) {
                DrawList swap = ghostList;
                ghostList = drawList;
                drawList = swap;
            }
            size = record(styled(element, style), drawList);
            if (!size.equals(before)) {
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
            previewSize = record(styled(element, style), previewList);
        }

        private Size record(Element element, DrawList out) {
            out.clear();
            LayoutNode node = elementLayout.layout(element, Constraints.UNBOUNDED);
            elementLayout.paint(node, 0, 0, theme, out);
            return new Size(node.width(), node.height());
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
