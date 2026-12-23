package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Ranks a whole profile, well over a hundred mobs, each time a page is read. So nothing is made per mob. */
final class BestiaryRank {
    private BestiaryRank() {}

    static List<Family> sorted(Collection<Family> all, String order, Map<String, Double> rates, boolean hideLocked) {
        return first(all.size(), all, order, rates, hideLocked);
    }

    /** The first {@code limit} families: open ones before locked ones, then by {@code order}, then by name. */
    static List<Family> first(int limit, Collection<Family> all, String order, Map<String, Double> rates,
            boolean hideLocked) {
        var best = new ArrayList<Family>(Math.min(limit, all.size()));
        var metrics = new double[Math.min(limit, all.size())];
        for (Family family : all) {
            if (family.complete() || hideLocked && family.locked()) continue;
            double metric = metric(family, order, rates);
            int at = best.size();
            while (at > 0 && before(family, metric, best.get(at - 1), metrics[at - 1])) at--;
            if (at >= metrics.length) continue;
            if (best.size() == metrics.length) best.removeLast();
            System.arraycopy(metrics, at, metrics, at + 1, best.size() - at);
            best.add(at, family);
            metrics[at] = metric;
        }
        return List.copyOf(best);
    }

    /** The open family with the fewest kills to its next tier, or null when no count is known. */
    static Family closest(Collection<Family> all) {
        Family closest = null;
        for (Family family : all) {
            if (family.locked() || family.toNext() < 0) continue;
            if (closest == null || before(family, family.toNext(), closest, closest.toNext())) closest = family;
        }
        return closest;
    }

    private static boolean before(Family a, double metric, Family b, double other) {
        if (a.locked() != b.locked()) return b.locked();
        int by = Double.compare(metric, other);
        return by < 0 || by == 0 && a.name().compareTo(b.name()) < 0;
    }

    private static double metric(Family f, String order, Map<String, Double> rates) {
        switch (order) {
            case "max" -> {
                return f.toMax() < 0 ? Double.POSITIVE_INFINITY : f.toMax();
            }
            case "share" -> {
                return -f.nextShare().orElse(-1);
            }
            case "time" -> {
                Double rate = rates.get(f.key());
                return rate == null || f.toNext() < 0 ? Double.POSITIVE_INFINITY : f.toNext() / rate;
            }
            default -> {
                return f.toNext() < 0 ? Double.POSITIVE_INFINITY : f.toNext();
            }
        }
    }
}
