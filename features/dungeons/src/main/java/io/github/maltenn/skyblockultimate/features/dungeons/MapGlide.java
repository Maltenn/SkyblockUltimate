package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.MapMarks.Spot;
import java.util.ArrayList;
import java.util.List;

/** Teammates glide from one reading of the map to the next, which is a quarter of a second away. */
final class MapGlide {
    /** A leap or a teleport pad is no walk. */
    private static final double JUMP = 12;
    private List<Spot> at = List.of();

    List<Spot> step(List<Spot> to) {
        if (at.equals(to)) return at;
        boolean same = at.size() == to.size();
        for (int i = 0; same && i < to.size(); i++) same = at.get(i).name().equals(to.get(i).name());
        if (!same) return at = to;
        var next = new ArrayList<Spot>(to.size());
        for (int i = 0; i < to.size(); i++) {
            var from = at.get(i);
            var goal = to.get(i);
            double dx = goal.x() - from.x(), dy = goal.y() - from.y(), far = Math.abs(dx) + Math.abs(dy);
            next.add(far > JUMP || far < .3 ? goal
                    : new Spot(from.x() + dx * .35, from.y() + dy * .35, goal.name(), goal.cls()));
        }
        return at = List.copyOf(next);
    }

    void clear() { at = List.of(); }
}
