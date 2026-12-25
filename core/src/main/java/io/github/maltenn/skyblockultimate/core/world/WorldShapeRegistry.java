package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.SafeColors;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The {@link WorldShapes} service. {@code platform} draws {@link #shapes()} every frame; the list is
 * rebuilt only after a change, so drawing allocates nothing in steady state.
 */
public final class WorldShapeRegistry implements WorldShapes {
    /** Most shapes drawn in one frame, so a broken feature cannot stall the game. */
    public static final int MAX_SHAPES = 2_000;

    private final ClientThread thread;
    private final Set<Group> groups = new LinkedHashSet<>();
    private List<Shape> snapshot = List.of();
    private boolean dirty;
    private List<Tagged> tagged = List.of();
    private boolean safeColors;

    /** @param owner the handle the shapes belong to, the same one for as long as it lives */
    public record Tagged(String category, List<Shape> shapes, Tone target, Object owner, boolean living) {}

    public List<Tagged> tagged() {
        shapes();
        return tagged;
    }

    public WorldShapeRegistry(ClientThread thread) {
        this.thread = Objects.requireNonNull(thread);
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
        thread.check("WorldShapes.add");
        Group group = new Group(List.copyOf(shapes));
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
                if (group.shapes.isEmpty()) continue;
                List<Shape> batch = group.shapes.size() <= remaining ? group.shapes
                        : List.copyOf(group.shapes.subList(0, remaining));
                if (safeColors) batch = batch.stream().map(SafeColors::map).toList();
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
        private List<Shape> shapes;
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

        Group(List<Shape> shapes) {
            this.shapes = shapes;
        }

        @Override
        public void set(List<? extends Shape> next) {
            thread.check("WorldShapes.set");
            // Nine of ten calls hand over what is there already, and one new list has every mark of all features copied.
            if (!closed && !shapes.equals(next)) {
                shapes = List.copyOf(next);
                dirty = true;
            }
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                groups.remove(this);
                dirty = true;
            }
        }
    }
}
