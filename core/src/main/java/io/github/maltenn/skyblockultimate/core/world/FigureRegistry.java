package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.FigureModel;
import io.github.maltenn.skyblockultimate.api.world.FigurePose;
import io.github.maltenn.skyblockultimate.api.world.Figures;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;

/** The {@link Figures} service. {@code platform} draws {@link #shown()} every frame. */
public final class FigureRegistry implements Figures {
    /** Most figures drawn at once, so a broken feature cannot stall the game. */
    public static final int MOST = 8;
    private static final double TICK_NANOS = 50_000_000;
    /** A longer step is a new place, not a movement. */
    private static final double STEP = 8;

    private final ClientThread thread;
    private final LongSupplier nanos;
    private final List<Shown> shown = new ArrayList<>();

    public FigureRegistry(ClientThread thread, LongSupplier nanos) {
        this.thread = Objects.requireNonNull(thread);
        this.nanos = Objects.requireNonNull(nanos);
    }

    @Override
    public Handle add(FigureModel model) {
        thread.check("Figures.add");
        return new Shown(Objects.requireNonNull(model));
    }

    /** Those that have a pose, oldest first. Do not keep the list. */
    public List<Shown> shown() {
        return shown;
    }

    public final class Shown implements Handle {
        private final FigureModel model;
        private FigurePose from, to;
        private long since;
        private boolean closed;

        private Shown(FigureModel model) {
            this.model = model;
        }

        public FigureModel model() {
            return model;
        }

        public FigurePose from() {
            return from;
        }

        public FigurePose to() {
            return to;
        }

        /** How much of the way from the last pose to this one is done, 0 to 1. */
        public double part(long now) {
            return Math.clamp((now - since) / TICK_NANOS, 0, 1);
        }

        @Override
        public void pose(FigurePose pose) {
            thread.check("Figures.pose");
            Objects.requireNonNull(pose);
            if (closed) return;
            boolean moves = to != null && to.feet().distanceTo(pose.feet()) <= STEP;
            from = moves ? to : pose;
            if (to == null && shown.size() < MOST) shown.add(this);
            to = pose;
            since = nanos.getAsLong();
        }

        @Override
        public void hide() {
            thread.check("Figures.hide");
            shown.remove(this);
            from = to = null;
        }

        @Override
        public void close() {
            hide();
            closed = true;
        }
    }
}
