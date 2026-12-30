package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.PerFeature;
import io.github.maltenn.skyblockultimate.core.ui.SafeColors;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The {@link WorldShapes} service. {@code platform} draws {@link #shapes()} every frame; the list is
 * rebuilt only after a change, so drawing allocates nothing in steady state.
 */
public final class WorldShapeRegistry implements WorldShapes, PerFeature<WorldShapes> {
    /** Most shapes drawn in one frame, so a broken feature cannot stall the game. */
    public static final int MAX_SHAPES = 2_000;

    private final ClientThread thread;
    private final Set<Group> groups = new LinkedHashSet<>();
    private List<Shape> snapshot = List.of();
    private boolean dirty;
    private List<Tagged> tagged = List.of();
    private boolean safeColors;
    private final Settings settings;
    private Predicate<Id> shown = _ -> true;

    /** @param owner the handle the shapes belong to, the same one for as long as it lives */
    public record Tagged(String category, List<Shape> shapes, Tone target, Object owner, boolean living) {}

    public List<Tagged> tagged() {
        shapes();
        return tagged;
    }

    /** Without settings every mark is drawn as its feature gave it. */
    public WorldShapeRegistry(ClientThread thread) {
        this(thread, null);
    }

    public WorldShapeRegistry(ClientThread thread, Settings settings) {
        this.thread = Objects.requireNonNull(thread);
        this.settings = settings;
    }

    @Override
    public WorldShapes forFeature(Id id) {
        return shapes -> add(id, shapes);
    }

    /**
     * Which features' marks are drawn now, asked again after every change of any mark. What is left out comes back as it
     * was. Call it again when the answer changes. Marks that no feature owns always show.
     */
    public void setShown(Predicate<Id> shown) {
        thread.check("WorldShapes.setShown");
        this.shown = Objects.requireNonNull(shown);
        dirty = true;
    }

    /** Colour-blind safe colours ({@link SafeColors}) for the marks that show good, soon or bad. */
    public void setSafeColors(boolean on) {
        if (safeColors != on) {
            safeColors = on;
            dirty = true;
        }
    }

    @Override
    public Handle add(List<? extends Shape> shapes) {
        return add(null, shapes);
    }

    private Handle add(Id feature, List<? extends Shape> shapes) {
        thread.check("WorldShapes.add");
        Group group = new Group(feature, List.copyOf(shapes));
        groups.add(group);
        dirty = true;
        return group;
    }

    /** Every shape to draw now. Valid until the next change; do not keep it. */
    public List<Shape> shapes() {
        if (dirty) {
            List<Shape> all = new ArrayList<>(Math.max(16, snapshot.size()));
            List<Tagged> next = new ArrayList<>();
            for (Group group : groups) {
                int remaining = MAX_SHAPES - all.size();
                if (remaining == 0) break;
                if (group.feature != null && !shown.test(group.feature)) continue;
                List<Shape> own = safeColors ? group.safe() : group.styled();
                if (own.isEmpty()) continue;
                List<Shape> batch = own.size() <= remaining ? own : List.copyOf(own.subList(0, remaining));
                all.addAll(batch);
                next.add(new Tagged(group.category, batch, group.target, group, group.living));
            }
            tagged = List.copyOf(next);
            snapshot = List.copyOf(all);
            dirty = false;
        }
        return snapshot;
    }

    private final class Group implements Handle {
        private final Id feature;
        private List<Shape> shapes;
        /** {@link #shapes} the way the player wants them, or null until asked. */
        private List<Shape> styled;
        private String style;
        private Subscription following;
        private List<Shape.Label> words = List.of();
        private Map<Integer, Tone> meanings = Map.of();
        private boolean closed;
        private String category;
        private Tone target;
        private boolean living;

        @Override
        public void visibleTarget(Tone tone) {
            thread.check("WorldShapes.visibleTarget");
            if (!closed && target != tone) {
                target = tone;
                dirty = true;
            }
        }

        @Override
        public void category(String next) {
            thread.check("WorldShapes.category");
            if (next != null && !MarkerLook.category(next)) throw new IllegalArgumentException(next);
            if (!closed && !Objects.equals(category, next)) {
                category = next;
                dirty = true;
            }
        }

        @Override
        public void living() {
            thread.check("WorldShapes.living");
            if (!closed && !living) {
                living = true;
                dirty = true;
            }
        }

        Group(Id feature, List<Shape> shapes) {
            this.feature = feature;
            this.shapes = shapes;
        }

        @Override
        public void style(Setting<String> mark) {
            thread.check("WorldShapes.style");
            if (!MarkStyle.is(mark)) throw new IllegalArgumentException(mark.id() + " is no MarkStyle");
            if (closed || settings == null) return;
            if (following != null) following.close();
            following = settings.onChange(mark, this::restyle);
            restyle(settings.get(mark));
        }

        private void restyle(String next) {
            style = next;
            styled = null;
            dirty = true;
        }

        private List<Shape> styled() {
            if (style == null) return shapes;
            if (styled == null) styled = MarkStyles.apply(shapes, style);
            return styled;
        }

        @Override
        public void meaning(int rgb, Tone tone) {
            thread.check("WorldShapes.meaning");
            var next = new HashMap<>(meanings);
            next.put(rgb & 0xFFFFFF, Objects.requireNonNull(tone));
            meanings = Map.copyOf(next);
            dirty = true;
        }

        /** With the words, all in the safe colours. */
        private List<Shape> safe() {
            return Stream.concat(styled().stream(), words.stream()).map(shape -> SafeColors.map(shape, meanings)).toList();
        }

        @Override
        public void set(List<? extends Shape> next) {
            set(next, List.of());
        }

        @Override
        public void set(List<? extends Shape> next, List<Shape.Label> nextWords) {
            thread.check("WorldShapes.set");
            // Nine of ten calls hand over what is there already, and one new list has every mark of all features copied.
            if (!closed && !(shapes.equals(next) && words.equals(nextWords))) {
                shapes = List.copyOf(next);
                styled = null;
                words = List.copyOf(nextWords);
                dirty = true;
            }
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                if (following != null) following.close();
                groups.remove(this);
                dirty = true;
            }
        }
    }
}
