package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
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

    public WorldShapeRegistry(ClientThread thread) {
        this.thread = Objects.requireNonNull(thread);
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
            List<Shape> all = new ArrayList<>();
            for (Group group : groups) {
                for (Shape shape : group.shapes) {
                    if (all.size() < MAX_SHAPES) {
                        all.add(shape);
                    }
                }
            }
            snapshot = List.copyOf(all);
            dirty = false;
        }
        return snapshot;
    }

    private final class Group implements Handle {
        private List<Shape> shapes;
        private boolean closed;

        Group(List<Shape> shapes) {
            this.shapes = shapes;
        }

        @Override
        public void set(List<? extends Shape> next) {
            thread.check("WorldShapes.set");
            if (!closed) {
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
