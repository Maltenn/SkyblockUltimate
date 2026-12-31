package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.MaterialWay.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Picks a way for every material so that one trip brings several. Times decide where both are known, otherwise the island
 * that most of the list can come from; nothing is called the best where it was not compared.
 */
record MaterialTrips(List<Pick> picks) {
    /** The headings of what needs no trip. */
    static final String MINIONS = "Minions", BUY = "Buy", NONE = "No source known";

    /**
     * @param main what the list shows, null when nothing is known
     * @param side the other of a trip and a minion, or null
     */
    record Pick(ShoppingListPlan.Leaf leaf, List<MaterialWay> ways, MaterialWay main, MaterialWay side, String group) {
        /** Mobs of one island that have it, 0 where one way stands for itself. */
        long mobs() {
            if (main == null || main.kind() != Kind.MOB || main.timed()) return 0;
            long count = ways.stream().filter(way -> way.kind() == Kind.MOB && way.island().equals(main.island())).count();
            return count > 1 ? count : 0;
        }

        /** In a word or two: a mob by name only when there is no choice of them. */
        String place() { return mobs() > 0 ? MaterialWay.title(main.island()) : main.name(); }
    }

    /** @param market buys what has a price, as the shopping list always did */
    static MaterialTrips of(List<ShoppingListPlan.Leaf> leaves, boolean market, boolean orders,
                            Function<ShoppingListPlan.Leaf, List<MaterialWay>> source) {
        var ways = new LinkedHashMap<ShoppingListPlan.Leaf, List<MaterialWay>>();
        for (var leaf : leaves) ways.put(leaf, source.apply(leaf));
        var chosen = new HashMap<ShoppingListPlan.Leaf, MaterialWay>();
        var open = new LinkedHashMap<ShoppingListPlan.Leaf, List<MaterialWay>>();
        var trips = new HashMap<String, Integer>();
        ways.forEach((leaf, all) -> {
            if (market && leaf.total(orders) > 0) return;
            var decided = decided(all);
            if (decided != null) {
                chosen.put(leaf, decided);
                if (decided.trip()) trips.merge(decided.island(), 1, Integer::sum);
                return;
            }
            var some = candidates(all);
            if (!some.isEmpty()) open.put(leaf, some);
            else minion(all).ifPresent(way -> chosen.put(leaf, way));
        });
        while (!open.isEmpty()) {
            var reach = new LinkedHashMap<String, Integer>();
            for (var some : open.values()) {
                Set<String> islands = new LinkedHashSet<>();
                some.forEach(way -> islands.add(way.island()));
                islands.forEach(island -> reach.merge(island, 1, Integer::sum));
            }
            // The first of equals stands where the first material of the list comes from.
            String best = null;
            int most = 0;
            for (var entry : reach.entrySet()) {
                int count = entry.getKey().isEmpty() ? 0 : entry.getValue() + trips.getOrDefault(entry.getKey(), 0);
                if (best == null || count > most) {
                    best = entry.getKey();
                    most = count;
                }
            }
            String island = best;
            for (var entries = open.entrySet().iterator(); entries.hasNext();) {
                var entry = entries.next();
                var here = entry.getValue().stream().filter(way -> way.island().equals(island)).findFirst();
                if (here.isEmpty()) continue;
                chosen.put(entry.getKey(), here.get());
                trips.merge(island, 1, Integer::sum);
                entries.remove();
            }
        }
        var picks = new ArrayList<Pick>();
        ways.forEach((leaf, all) -> {
            var main = chosen.get(leaf);
            var side = main == null ? null : main.trip() ? minion(all).orElse(null)
                    : fastest(all.stream().filter(MaterialWay::trip).toList());
            String group = market && leaf.total(orders) > 0 ? BUY : main == null ? NONE
                    : main.kind() == Kind.MINION ? MINIONS : MaterialWay.title(main.island());
            picks.add(new Pick(leaf, all, main, side, group));
        });
        var sizes = new HashMap<String, Integer>();
        picks.forEach(pick -> sizes.merge(pick.group(), 1, Integer::sum));
        // Stable: the order of the shopping list stays inside a trip.
        picks.sort(Comparator.comparingInt((Pick pick) -> rank(pick.group())).thenComparingInt(pick -> -sizes.get(pick.group()))
                .thenComparing(Pick::group));
        return new MaterialTrips(List.copyOf(picks));
    }

    private static int rank(String group) {
        return switch (group) {
            case BUY -> 0;
            case "Anywhere" -> 2;
            case MINIONS -> 3;
            case NONE -> 4;
            default -> 1;
        };
    }

    private static java.util.Optional<MaterialWay> minion(List<MaterialWay> ways) {
        return ways.stream().filter(way -> way.kind() == Kind.MINION && way.open()).findFirst()
                .or(() -> ways.stream().filter(way -> way.kind() == Kind.MINION).findFirst());
    }

    private static MaterialWay fastest(List<MaterialWay> ways) {
        return ways.stream().filter(way -> way.open() && way.timed()).min(Comparator.comparingDouble(MaterialWay::hours)).orElse(null);
    }

    /** The way that times alone settle, or null. A minion that is no slower wins: it works by itself. */
    private static MaterialWay decided(List<MaterialWay> ways) {
        var trip = fastest(ways.stream().filter(MaterialWay::trip).toList());
        if (trip == null) return null;
        var minion = ways.stream().filter(way -> way.kind() == Kind.MINION && way.open()).findFirst();
        return minion.isPresent() && minion.get().hours() <= trip.hours() ? minion.get() : trip;
    }

    /** What is worth a trip when no time is known. Mobs only lead where nothing easier does, and not the hopeless ones. */
    private static List<MaterialWay> candidates(List<MaterialWay> ways) {
        var trips = ways.stream().filter(way -> way.open() && way.trip()).toList();
        var easy = trips.stream().filter(MaterialWay::easy).toList();
        if (!easy.isEmpty()) return easy;
        double most = trips.stream().mapToDouble(MaterialWay::yield).max().orElse(0);
        return trips.stream().filter(way -> way.yield() >= most / 10).toList();
    }

    Pick find(String key) {
        return picks.stream().filter(pick -> pick.leaf().key().equals(key)).findFirst().orElse(null);
    }

    /** Everything else that comes from the same island. */
    List<Pick> together(Pick pick) {
        return pick.main() == null || !pick.main().trip() || pick.main().island().isEmpty() ? List.of()
                : picks.stream().filter(other -> other != pick && other.group().equals(pick.group())).toList();
    }
}
