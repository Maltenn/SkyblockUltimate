package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class FairySoulShapes implements AutoCloseable {
    private static final int COLOR = 0xFFE08CFF;
    private final WorldShapes.Handle marks;
    private final WorldShapes.Handle line;
    private final Waypoints waypoints;
    private final Settings settings;
    private final Map<Pos, Subscription> targets = new HashMap<>();
    /** The live name of the island the targets are on, and the soul added last. */
    private String targetIsland;
    private Pos newest;
    private record Mark(Pos point, boolean done, boolean visible) {}
    private List<Mark> last = List.of();
    /** The outline and the label of each of {@link #last}. */
    private List<Shape> pairs = List.of();
    private List<Shape> segments = List.of();
    private Vec3 previous;
    private Route way = Route.NONE;
    private List<Pos> order = List.of();

    FairySoulShapes(FeatureContext context) {
        waypoints = context.service(Waypoints.class);
        settings = context.service(Settings.class);
        var shapes = context.service(WorldShapes.class);
        marks = context.own(shapes.add(List.of()));
        marks.category(MarkerLook.HELPERS);
        marks.style(FairySouls.MARK);
        line = context.own(shapes.add(List.of()));
        line.category(MarkerLook.ROUTE);
    }

    /**
     * @param island its live name, as waypoints are kept
     * @param held the soul a known way leads to: marked first, also when others are nearer. Null without one
     */
    void marks(String island, Vec3 feet, List<Pos> points, Set<Pos> known, Pos held, boolean force) {
        if (!force && feet.equals(previous)) return;
        previous = feet;
        long range = settings.get(FairySouls.THROUGH_WALLS_RANGE);
        List<Mark> next = List.of();
        if (settings.get(FairySouls.MARKERS)) {
            boolean show = settings.get(FairySouls.SHOW_FOUND);
            next = points.stream().filter(p -> show || !known.contains(p))
                    .sorted(Comparator.comparingDouble(p -> p.equals(held) ? -1 : p.squared(feet)))
                    .limit(settings.get(FairySouls.MAX_MARKERS))
                    .map(p -> new Mark(p, known.contains(p), range > 0 && p.squared(feet) <= range * range))
                    .toList();
        }
        if (!next.equals(last)) {
            var before = last;
            var drawn = pairs;
            last = next;
            var shapes = new ArrayList<Shape>(next.size() * 2);
            for (Mark mark : next) {
                // A find changes one or two of them.
                int same = before.indexOf(mark) * 2;
                if (same >= 0) {
                    shapes.add(drawn.get(same));
                    shapes.add(drawn.get(same + 1));
                    continue;
                }
                Pos p = mark.point;
                int color = mark.done ? 0x809CA3AF : COLOR;
                String name = mark.done ? "Found" : "Fairy Soul";
                shapes.add(new Shape.Outline(Box.around(p.center().add(0, -.3, 0), .6, .6),
                        color, false, mark.visible));
                shapes.add(new Shape.Label(p.center().add(0, .8, 0), name, color, mark.visible, true));
            }
            target(island, next.stream().filter(mark -> !mark.done).map(Mark::point).toList());
            pairs = List.copyOf(shapes);
            marks.set(pairs);
        }
    }

    /**
     * Those that stay are left alone. Warp suggestions follow the newest target, so the first soul is added last.
     *
     * @param souls the first one first
     */
    private void target(String island, List<Pos> souls) {
        if (!island.equals(targetIsland)) close();
        targetIsland = island;
        targets.entrySet().removeIf(entry -> {
            boolean gone = !souls.contains(entry.getKey());
            if (gone) entry.getValue().close();
            return gone;
        });
        for (Pos p : souls.reversed()) {
            boolean first = p.equals(souls.getFirst());
            if (first && !p.equals(newest) && targets.containsKey(p)) targets.remove(p).close();
            if (targets.containsKey(p)) continue;
            targets.put(p, waypoints.temporary(island, new Waypoint("Fairy Soul", p.x(), p.y(), p.z(), COLOR)));
            newest = p;
        }
    }

    /** Along the known way to the first soul, else straight. The legs after it are straight. */
    void line(Vec3 feet, List<Pos> route, Route next, boolean force) {
        if (!force && !next.isEmpty() && next == way && route == order) return;
        way = next;
        order = route;
        var lines = new ArrayList<Shape>();
        Vec3 from = feet;
        if (settings.get(FairySouls.ROUTE)) {
            int legs = Math.min(route.size(), settings.get(FairySouls.ROUTE_LENGTH).intValue());
            for (int i = 0; i < legs; i++) {
                Vec3 to = route.get(i).center();
                if (i == 0 && !next.isEmpty()) lines.addAll(LeadLine.shapes(next, COLOR));
                else lines.add(new Shape.Line(from, to, COLOR, false));
                from = to;
            }
        }
        if (!segments.equals(lines)) {
            segments = List.copyOf(lines);
            line.set(segments);
        }
    }

    void clear() {
        previous = null;
        close();
        last = List.of();
        pairs = List.of();
        segments = List.of();
        way = Route.NONE;
        order = List.of();
        marks.set(List.of());
        line.set(List.of());
    }

    @Override public void close() {
        targets.values().forEach(Subscription::close);
        targets.clear();
        newest = null;
    }
}
