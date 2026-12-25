package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

/** Short-lived sight reads, independent of route order and the waypoint look. */
final class BurrowFaces {
    static final ValueKey<Boolean> COVERED = ValueKey.of("diana.burrow_covered", Boolean.class);
    static final ValueKey<Long> PERCENT = ValueKey.of("diana.burrow_open_percent", Long.class);

    /** As strong as the inside of an outlined block. */
    private static final int FILL = 0x60;

    private record Target(Vec3 corner, int colour) {}
    private final FeatureContext context;
    private final VisibleBlocks sight;
    private final WorldShapes.Handle shapes;
    private final ValuePublisher<Boolean> covered;
    private final ValuePublisher<Long> percent;
    private List<Target> targets = List.of();
    private List<Shape> drawn = List.of();
    private Subscription timer;
    private Runnable redraw;
    private long last = -1;
    private int blocked, full;

    BurrowFaces(FeatureContext context, Values values) {
        this.context = context;
        sight = context.service(VisibleBlocks.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        covered = context.own(values.publish(COVERED));
        percent = context.own(values.publish(PERCENT));
    }

    void refresh(List<Burrow> all, Vec3 feet, int radius, ToIntFunction<Burrow> colour, Runnable redraw) {
        if (feet == null || all.isEmpty() || !sight.available()) {
            clear();
            return;
        }
        var near = new ArrayList<Burrow>();
        for (Burrow b : all) {
            if ((radius == 0 || !b.id().equals(SpadeGuess.ID)) && b.centre().distanceTo(feet) <= 7) near.add(b);
        }
        if (near.isEmpty()) {
            clear();
            return;
        }
        near.sort(Comparator.comparingDouble(b -> b.centre().distanceTo(feet)));
        var next = new ArrayList<Target>(3);
        for (Burrow b : near) {
            next.add(new Target(new Vec3(b.x(), b.y(), b.z()), colour.applyAsInt(b)));
            if (next.size() == 3) break;
        }
        this.redraw = redraw;
        if (!targets.equals(next)) {
            targets = next;
            sample();
        }
        if (timer == null) timer = context.scheduler().every(1, () -> {
            if (sample()) this.redraw.run();
        });
    }

    void clear() {
        if (timer == null) return;
        timer.close();
        timer = null;
        redraw = null;
        targets = List.of();
        sample();
    }

    boolean covered(Burrow b) { return marked(b, blocked); }
    boolean stepAside(Burrow b) { return marked(b, full); }

    private boolean marked(Burrow b, int mask) {
        for (int i = 0; mask != 0; i++, mask >>>= 1) {
            if ((mask & 1) == 0) continue;
            Vec3 p = targets.get(i).corner;
            if (p.x() == b.x() && p.y() == b.y() && p.z() == b.z()) return true;
        }
        return false;
    }

    /** A fan of pieces with four corners. The last corner twice makes a triangle. */
    private static void fill(List<Vec3> part, int argb, List<Shape> into) {
        for (int i = 1; i + 1 < part.size(); i += 2)
            into.add(new Shape.Quad(part.getFirst(), part.get(i), part.get(i + 1), part.get(Math.min(i + 2, part.size() - 1)), argb));
    }

    // Only a change in coverage or the hint requires redrawing ordinary markers.
    private boolean sample() {
        int nextBlocked = 0, nextFull = 0;
        long nearest = -1;
        List<Shape> patches = null;
        for (int i = 0; i < targets.size(); i++) {
            Target target = targets.get(i);
            var faces = sight.clickFaces(target.corner).orElse(null);
            if (faces == null) continue;
            nextBlocked |= 1 << i;
            if (faces.open() == 0) nextFull |= 1 << i;
            if (nearest < 0) nearest = Math.round(100.0 * faces.open() / faces.inView());
            if (patches == null) patches = new ArrayList<>();
            for (var part : faces.patches()) fill(part, target.colour & 0xFFFFFF | FILL << 24, patches);
        }
        if (patches == null) patches = List.of();
        if (!drawn.equals(patches)) {
            drawn = List.copyOf(patches);
            shapes.set(drawn);
        }
        if (nearest != last) {
            if (nearest < 0) {
                covered.clear();
                percent.clear();
            } else {
                if (last < 0) covered.set(true);
                percent.set(nearest);
            }
            last = nearest;
        }
        boolean changed = blocked != nextBlocked || full != nextFull;
        blocked = nextBlocked;
        full = nextFull;
        return changed;
    }
}
