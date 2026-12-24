package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;

final class SoulRoute {
    private SoulRoute() {}

    static List<Pos> plan(Vec3 feet, List<Pos> missing) { return plan(feet, null, missing); }

    /** @param first where to go first, or null for the nearest */
    static List<Pos> plan(Vec3 feet, Pos first, List<Pos> missing) {
        Pos[] order = nearest(feet, first, missing);
        // Keep the first destination. Each reversal changes only its two boundary edges.
        for (int i = 1; i < order.length - 1; i++) {
            Pos a = order[i - 1];
            for (int j = i + 1; j < order.length; j++) {
                Pos end = j + 1 < order.length ? order[j + 1] : null;
                double old = length(a, order[i]) + length(order[j], end);
                double next = length(a, order[j]) + length(order[i], end);
                if (next < old) {
                    for (int l = i, r = j; l < r; l++, r--) swap(order, l, r);
                }
            }
        }
        return List.of(order);
    }

    /**
     * @param first where to go first, or null for the nearest
     * @param round the order by walking distance, which comes next as it is. The places it leaves out are last
     */
    static List<Pos> plan(Vec3 feet, Pos first, List<Pos> round, List<Pos> missing) {
        if (round.isEmpty()) return plan(feet, first, missing);
        if (round.getFirst().equals(first) && round.size() == missing.size()) return round;
        var order = new LinkedHashSet<Pos>();
        if (first != null) order.add(first);
        order.addAll(round);
        var rest = missing.stream().filter(p -> !order.contains(p)).toList();
        if (!rest.isEmpty()) order.addAll(plan(round.getLast().center(), rest));
        return List.copyOf(order);
    }

    private static double length(Pos p, Pos q) { return q == null ? 0 : Math.sqrt(p.squared(q)); }

    static Pos[] nearest(Vec3 feet, Pos first, List<Pos> missing) {
        Pos[] order = missing.toArray(Pos[]::new);
        if (order.length > 120) {
            Arrays.sort(order, Comparator.comparingDouble(p -> p.equals(first) ? -1 : p.squared(feet)));
            order = Arrays.copyOf(order, 120);
        }
        for (int i = 0; i < order.length; i++) {
            int best = i;
            double min = Double.POSITIVE_INFINITY;
            for (int j = i; j < order.length; j++) {
                double d = i == 0 ? order[j].equals(first) ? -1 : order[j].squared(feet) : order[j].squared(order[i - 1]);
                if (d < min) {
                    min = d;
                    best = j;
                }
            }
            swap(order, i, best);
        }
        return order;
    }

    private static void swap(Pos[] points, int i, int j) {
        Pos old = points[i];
        points[i] = points[j];
        points[j] = old;
    }
}
