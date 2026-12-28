package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lets marks and guide lines in the world fade in and out instead of popping, one group (a feature's
 * handle) at a time. Marks that move or change within a group are drawn as they are; only a group with
 * nothing before, or nothing after, fades. At rest the registry's own list is handed on and nothing is
 * allocated.
 *
 * <p>A feature may drop its handle and add a new one for the same thing. A group that comes while one of
 * its category goes therefore takes its place at full strength, so nothing flickers.
 */
public final class MarkFades {
    static final double IN_MS = 160;
    static final double OUT_MS = 120;
    /** A pause this long (another world, a loading screen) is no moment to fade anything over. */
    static final double PAUSE_MS = 250;
    /** Larger groups (routes with hundreds of marks) are not copied for a fade. */
    static final int MOST_SHAPES = 64;
    private static final double RESTING = Double.NEGATIVE_INFINITY;

    private static final class State {
        WorldShapeRegistry.Tagged last;
        double since;
        boolean leaving;
        int seen;
    }

    private final Map<Object, State> states = new IdentityHashMap<>();
    private final List<WorldShapeRegistry.Tagged> out = new ArrayList<>();
    private List<WorldShapeRegistry.Tagged> before = List.of();
    private double lastTime = RESTING;
    private boolean fading;
    private int frame;

    /**
     * The groups to draw in this frame.
     *
     * @param now {@link WorldShapeRegistry#tagged()}
     * @param time milliseconds on a steady clock
     * @param still true for no motion at all
     */
    public List<WorldShapeRegistry.Tagged> of(List<WorldShapeRegistry.Tagged> now, double time, boolean still) {
        boolean paused = still || time - lastTime > PAUSE_MS;
        lastTime = time;
        if (paused) {
            states.clear();
            fading = false;
        }
        if (paused || now != before) {
            compare(now, time, paused);
            before = now;
        }
        if (!fading) {
            return now;
        }
        out.clear();
        fading = false;
        for (int i = 0; i < now.size(); i++) {
            WorldShapeRegistry.Tagged group = now.get(i);
            double t = (time - states.get(group.owner()).since) / IN_MS;
            fading |= t < 1;
            out.add(t >= 1 ? group : faded(group, (float) Math.max(0, t), true));
        }
        for (var states = this.states.values().iterator(); states.hasNext();) {
            State state = states.next();
            if (!state.leaving) {
                continue;
            }
            double t = (time - state.since) / OUT_MS;
            if (t >= 1) {
                states.remove();
                continue;
            }
            fading = true;
            out.add(faded(state.last, (float) (1 - Math.max(0, t)), false));
        }
        return out;
    }

    private void compare(List<WorldShapeRegistry.Tagged> now, double time, boolean paused) {
        frame++;
        boolean came = false;
        for (int i = 0; i < now.size(); i++) {
            WorldShapeRegistry.Tagged group = now.get(i);
            State state = states.get(group.owner());
            if (state == null || state.leaving) {
                if (state == null) {
                    state = new State();
                    states.put(group.owner(), state);
                    state.since = paused || !fades(group) ? RESTING : time;
                } else {
                    // Back before it was gone: on from the strength it still has.
                    state.since = time - Math.max(0, 1 - (time - state.since) / OUT_MS) * IN_MS;
                    fading = true;
                }
                state.leaving = false;
                came |= state.since == time;
            }
            state.last = group;
            state.seen = frame;
        }
        for (var all = states.values().iterator(); all.hasNext();) {
            State state = all.next();
            if (state.seen == frame) {
                continue;
            }
            if (!state.leaving) {
                state.leaving = true;
                state.since = time;
            }
            if (!fades(state.last) || came && replaced(now, state.last, time)) {
                all.remove();
            } else {
                fading = true;
            }
        }
        fading |= came;
    }

    /** Whether a group that just came stands for this one; it then shows at once. */
    private boolean replaced(List<WorldShapeRegistry.Tagged> now, WorldShapeRegistry.Tagged gone, double time) {
        boolean found = false;
        for (int i = 0; i < now.size(); i++) {
            State state = states.get(now.get(i).owner());
            if (state.since == time && Objects.equals(now.get(i).category(), gone.category())) {
                state.since = RESTING;
                found = true;
            }
        }
        return found;
    }

    /** A group in a tone of its own takes its colour while drawing, so it cannot fade. */
    private static boolean fades(WorldShapeRegistry.Tagged group) {
        return group.target() == null && group.shapes().size() <= MOST_SHAPES;
    }

    private static WorldShapeRegistry.Tagged faded(WorldShapeRegistry.Tagged group, float share, boolean coming) {
        List<Shape> shapes = new ArrayList<>(group.shapes().size());
        for (Shape shape : group.shapes()) {
            Shape next = faded(shape, share, coming);
            if (next != null) {
                shapes.add(next);
            }
        }
        return new WorldShapeRegistry.Tagged(group.category(), shapes, group.target(), group.owner(), group.living());
    }

    /** The shape at a share of its strength; null where nothing should be drawn. */
    static Shape faded(Shape shape, float share, boolean coming) {
        return switch (shape) {
            case Shape.Outline s -> new Shape.Outline(s.box(), c(s.argb(), share), s.filled(), s.throughWalls());
            case Shape.Slide s -> new Shape.Slide(s.from(), s.to(), s.startMillis(), s.millis(), c(s.argb(), share), s.filled());
            case Shape.Line s -> new Shape.Line(s.from(), s.to(), c(s.argb(), share), s.throughWalls(), s.ground());
            case Shape.Round s -> new Shape.Round(s.center(), s.radius(), c(s.argb(), share), s.sphere());
            case Shape.Beam s -> new Shape.Beam(s.base(), c(s.argb(), share));
            // The game draws text of a very low alpha as opaque.
            case Shape.Label s -> (s.argb() >>> 24) * share < 26 ? null
                    : new Shape.Label(s.position(), s.text(), c(s.argb(), share), s.throughWalls(), s.showDistance());
            case Shape.Arc s -> new Shape.Arc(s.drops(), s.reach(), c(s.argb(), share));
            case Shape.Guide s -> new Shape.Guide(s.to(), s.level(), c(s.argb(), share), s.throughWalls(), s.ground());
            case Shape.Quad s -> new Shape.Quad(s.a(), s.b(), s.c(), s.d(), c(s.argb(), share));
            case Shape.Lead s -> new Shape.Lead(s.to(), c(s.argb(), share));
            case Shape.Tag s -> (s.argb() >>> 24) * share < 26 ? null : new Shape.Tag(s.entityId(), s.up(), s.text(), c(s.argb(), share));
            case Shape.GhostHead s -> new Shape.GhostHead(s.texture(), s.corners(), s.opacity() * share, c(s.argb(), share));
            // Bars, item pictures and block previews carry their strength elsewhere: they come at once and go at once.
            case Shape.Bar s -> coming ? s : null;
            case Shape.Ghost s -> coming ? s : null;
            case Shape.Icon s -> coming ? s : null;
        };
    }

    private static int c(int argb, float share) {
        return Colors.scaleAlpha(argb, share);
    }
}
