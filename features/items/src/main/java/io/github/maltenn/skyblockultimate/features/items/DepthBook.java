package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class DepthBook {
    record Level(double price, long amount, int orders) {
        Level {
            if (!Double.isFinite(price) || price <= 0 || amount <= 0 || orders <= 0)
                throw new IllegalArgumentException("Invalid level");
        }
    }

    record Depth(String productId, boolean buySide, List<Level> levels, long at) {
        Depth {
            if (productId.isBlank() || levels.isEmpty() || at < 0) throw new IllegalArgumentException();
            var cheapest = Comparator.comparingDouble(Level::price);
            levels = levels.stream().sorted(buySide ? cheapest.reversed() : cheapest).toList();
        }

        private long gap(Level level, double price) {
            long delta = Math.round(level.price * 10) - Math.round(price * 10);
            return buySide ? delta : -delta;
        }

        long amountBetter(double price) {
            return levels.stream().filter(l -> gap(l, price) > 0).mapToLong(Level::amount).reduce(0, DepthBook::sum);
        }

        long amountAt(double price) {
            return levels.stream().filter(l -> gap(l, price) == 0).mapToLong(Level::amount).reduce(0, DepthBook::sum);
        }

        boolean covers(double price) { return gap(levels.getLast(), price) <= 0; }
    }

    static Optional<Depth> of(String id, boolean buy, BazaarBook book) {
        var levels = (buy ? book.buyOrders() : book.sellOffers()).stream()
                .map(l -> new Level(l.pricePerUnit(), l.amount(), l.orders())).toList();
        long at = book.fetched().toEpochMilli();
        return levels.isEmpty() || at < 0 ? Optional.empty() : Optional.of(new Depth(id, buy, levels, at));
    }

    static long sum(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }

    private record Side(String id, boolean buy) {}
    private final Map<Side, Depth> snapshots = new LinkedHashMap<>();

    void put(Depth d) {
        var key = new Side(d.productId, d.buySide);
        snapshots.merge(key, d, (old, next) -> old.at > next.at ? old : next);
        if (snapshots.size() > OrderBook.LIMIT) {
            snapshots.remove(snapshots.entrySet().stream()
                    .min(Comparator.comparingLong(e -> e.getValue().at)).orElseThrow().getKey());
        }
    }

    Optional<Depth> get(String id, boolean buy) {
        return Optional.ofNullable(snapshots.get(new Side(id, buy)));
    }

    Iterable<Depth> all() { return snapshots.values(); }
}
