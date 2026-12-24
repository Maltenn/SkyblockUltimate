package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

final class FairySoulShapes implements AutoCloseable {
    private static final int COLOR = 0xFFE08CFF;
    private final WorldShapes.Handle marks;
    private final WorldShapes.Handle line;
    private final Waypoints waypoints;
    private final Settings settings;
    private final List<Subscription> targets = new ArrayList<>();
    private record Mark(Pos point, boolean done, boolean visible) {}
    private List<Mark> last = List.of();
    private List<Shape> segments = List.of();
    private Vec3 previous;

    FairySoulShapes(FeatureContext context) {
        waypoints = context.service(Waypoints.class);
        settings = context.service(Settings.class);
        var shapes = context.service(WorldShapes.class);
        marks = context.own(shapes.add(List.of()));
        marks.category(MarkerLook.HELPERS);
        line = context.own(shapes.add(List.of()));
        line.category(MarkerLook.ROUTE);
    }

    /** @param island its live name, as waypoints are kept */
    void update(String island, Vec3 feet, List<Pos> points, Set<Pos> known, List<Pos> route, boolean force) {
        if (!force && feet.equals(previous)) return;
        previous = feet;
        long range = settings.get(FairySouls.THROUGH_WALLS_RANGE);
        List<Mark> next = List.of();
        if (settings.get(FairySouls.MARKERS)) {
            boolean show = settings.get(FairySouls.SHOW_FOUND);
            next = points.stream().filter(p -> show || !known.contains(p))
                    .sorted(Comparator.comparingDouble(p -> p.squared(feet)))
                    .limit(settings.get(FairySouls.MAX_MARKERS))
                    .map(p -> new Mark(p, known.contains(p), range > 0 && p.squared(feet) <= range * range))
                    .toList();
        }
        if (!next.equals(last)) {
            close();
            last = next;
            var shapes = new ArrayList<Shape>();
            for (Mark mark : next) {
                Pos p = mark.point;
                int color = mark.done ? 0x809CA3AF : COLOR;
                String name = mark.done ? "Found" : "Fairy Soul";
                shapes.add(new Shape.Outline(Box.around(p.center().add(0, -.3, 0), .6, .6),
                        color, false, mark.visible));
                shapes.add(new Shape.Label(p.center().add(0, .8, 0), name, color, mark.visible, true));
            }
            // Warp suggestions follow the newest target: the nearest soul comes last.
            for (Mark mark : next.reversed()) {
                Pos p = mark.point;
                if (!mark.done) targets.add(waypoints.temporary(island, new Waypoint("Fairy Soul", p.x(), p.y(), p.z(), COLOR)));
            }
            marks.set(List.copyOf(shapes));
        }
        var lines = new ArrayList<Shape>();
        Vec3 from = feet;
        if (settings.get(FairySouls.ROUTE)) {
            int legs = Math.min(route.size(), settings.get(FairySouls.ROUTE_LENGTH).intValue());
            for (int i = 0; i < legs; i++) {
                Vec3 to = route.get(i).center();
                lines.add(new Shape.Line(from, to, COLOR, false));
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
        segments = List.of();
        marks.set(List.of());
        line.set(List.of());
    }

    @Override public void close() {
        targets.forEach(Subscription::close);
        targets.clear();
    }
}
