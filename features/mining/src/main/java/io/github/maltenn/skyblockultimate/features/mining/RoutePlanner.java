package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.CommissionPlaces.Source;
import io.github.maltenn.skyblockultimate.features.mining.CommissionPlaces.Spot;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

final class RoutePlanner {
    private RoutePlanner() {}

    record Need(String place, List<Spot> spots, String commission) {}
    record Stop(int order, String place, Vec3 pos, List<String> commissions, Source source, double distance) {}

    // At most six stops. Greedy keeps the first leg short without an exhaustive route search.
    /** @param first where to begin, or null for the nearest */
    static List<Stop> plan(Vec3 from, List<Need> needs, int max, Spot first) {
        var remaining = new TreeMap<String, List<Need>>();
        for (Need need : needs) {
            remaining.computeIfAbsent(need.place(), ignored -> new ArrayList<>()).add(need);
        }
        List<Stop> route = new ArrayList<>();
        while (route.size() < max) {
            // Sorted keys break ties by name. Reconsider all veins from each new origin.
            Stop best = null;
            for (var entry : remaining.entrySet()) {
                for (Need need : entry.getValue()) {
                    for (Spot spot : need.spots()) {
                        if (route.isEmpty() && first != null && !spot.equals(first)) continue;
                        double distance = from.distanceTo(spot.pos());
                        if (best == null || distance < best.distance()) {
                            best = new Stop(route.size() + 1, entry.getKey(), spot.pos(),
                                    entry.getValue().stream().map(Need::commission).toList(), spot.source(), distance);
                        }
                    }
                }
            }
            if (best == null) break;
            route.add(best);
            remaining.remove(best.place());
            from = best.pos();
        }
        return List.copyOf(route);
    }
}
