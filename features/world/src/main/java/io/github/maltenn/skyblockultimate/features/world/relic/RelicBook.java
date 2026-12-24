package io.github.maltenn.skyblockultimate.features.world.relic;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.relic.RelicCatalog.Relic;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** One profile's relics: the places it ticked off, and the game's own count from chat. */
final class RelicBook {
    /** From the feet to the place beside the relic. The two closest places are eleven blocks apart. */
    static final int MATCH_BLOCKS = 8;

    private final List<Relic> relics;
    private final TreeSet<Integer> ticked = new TreeSet<>();
    private int count;
    private int total;
    private boolean started;

    RelicBook(List<Relic> relics) {
        this.relics = relics;
        total = RelicCatalog.COUNT;
    }

    /** Whether this profile ever clicked a relic. */
    boolean started() { return started; }
    int total() { return total; }
    int found() { return Math.min(total, Math.max(ticked.size(), count)); }
    int left() { return total - found(); }
    boolean done() { return left() == 0; }
    /** Finds the game counts that have no place here. */
    int unknown() { return Math.max(0, count - ticked.size()); }
    boolean ticked(Relic relic) { return ticked.contains(relic.index()); }

    /** A new relic. The line's own count wins over ours. */
    Optional<Relic> find(Optional<Vec3> feet, long gameFound, long gameTotal) {
        var hit = tick(feet);
        if (gameFound >= 0 && gameFound <= gameTotal && gameTotal >= 1 && gameTotal <= 99) {
            count = (int) gameFound;
            total = (int) gameTotal;
        }
        return hit;
    }

    /** Ticks the closest relic, or none when that one is ticked already: never its neighbour. */
    Optional<Relic> tick(Optional<Vec3> feet) {
        started = true;
        return feet.flatMap(at -> relics.stream().filter(r -> r.distance(at) <= MATCH_BLOCKS)
                .min(Comparator.comparingDouble(r -> r.distance(at)))).filter(r -> ticked.add(r.index()));
    }

    void all() {
        started = true;
        relics.forEach(r -> ticked.add(r.index()));
        count = total;
    }

    void none() {
        started = true;
        ticked.clear();
        count = 0;
    }

    List<Relic> missing(Vec3 feet, int limit) {
        if (done()) return List.of();
        return relics.stream().filter(r -> !ticked(r))
                .sorted(Comparator.comparingDouble(r -> r.distance(feet))).limit(limit).toList();
    }

    List<Relic> known() { return relics.stream().filter(this::ticked).toList(); }

    String places() { return ticked.stream().map(String::valueOf).collect(Collectors.joining(",")); }
    String count() { return started ? count + "/" + total : ""; }

    static RelicBook restore(List<Relic> relics, String places, String count) {
        var book = new RelicBook(relics);
        if (count.isEmpty()) return book;
        try {
            String[] pair = count.split("/", -1);
            int found = Integer.parseInt(pair[0]), total = Integer.parseInt(pair[1]);
            if (pair.length != 2 || found < 0 || found > total || total < 1 || total > 99) return book;
            var ticked = new TreeSet<Integer>();
            if (!places.isEmpty()) for (String index : places.split(",", -1)) ticked.add(Integer.parseInt(index));
            if (!ticked.isEmpty() && (ticked.first() < 1 || ticked.last() > RelicCatalog.COUNT)) return book;
            book.ticked.addAll(ticked);
            book.count = found;
            book.total = total;
            book.started = true;
            return book;
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException damaged) {
            return book;
        }
    }
}
