package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;
import java.util.function.Function;

/** A snapshot shared by the publishers and the three menu providers. */
record AttributePlan(Map<String, Row> byId, List<Row> ranked, List<String> unpriced, long found, long maxed,
                     long levels, long all, long levelsMax, long ready, long coming, long shardsToMax, long costToMax,
                     boolean market, boolean pricing, boolean usingBox, boolean boxRead, long boxMinutes) {
    /**
     * @param ordered shards in the player's own Bazaar buy orders
     * @param hunting the Hunting level it still needs before a shard can be syphoned, 0 when nothing is in the way
     */
    record Row(AttributeEntry entry, long owned, long ordered, double unit, int hunting) {
        private long buy(int count) { return count < 0 ? -1 : Math.max(0, count - Math.max(owned, 0) - ordered); }
        /** The next level needs nothing but the orders. */
        boolean coming() { return hunting == 0 && entry.need() > 0 && !ready() && buyNext() == 0; }
        long buyNext() { return buy(entry.need()); }
        long buyMax() { return buy(entry.toMax()); }
        long costNext() { return cost(buyNext()); }
        long costMax() { return cost(buyMax()); }
        private long cost(long n) { return n < 0 || unit <= 0 ? -1 : Math.round(n * unit); }
        boolean ready() { return hunting == 0 && entry.need() > 0 && owned >= entry.need(); }
        boolean maxed() { return entry.maxed(); }
    }

    /** @param hunting the player's Hunting level, or -1 while it is not known: then nothing counts as out of reach */
    static AttributePlan build(AttributeBook book, long hunting, Map<String, Long> amounts, Map<String, Long> orders,
                               long boxMinutes, Prices prices,
                               String source, boolean useBox, String sort, String focus, boolean hideMaxed) {
        boolean market = prices.valuation() != Valuation.NPC;
        boolean pricing = market && !source.equals("none");
        Function<String, OptionalDouble> quote = source.equals("buy_order") ? prices::bazaarSell : prices::bazaarBuy;
        return calculate(book, hunting, amounts, orders, boxMinutes, quote, market, pricing, useBox, sort, focus, hideMaxed);
    }

    private static AttributePlan calculate(AttributeBook book, long hunting, Map<String, Long> amounts, Map<String, Long> orders,
                                           long boxMinutes,
                                           Function<String, OptionalDouble> quote, boolean market, boolean pricing,
                                           boolean useBox, String sort, String focus, boolean hideMaxed) {
        Map<String, Row> rows = new HashMap<>();
        List<Row> ranked = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        long known = 0, found = 0, maxed = 0, levels = 0, ready = 0, coming = 0, shards = 0, cost = 0;
        boolean hasQuote = false, unknownNeed = false;
        for (var saved : book.entries()) {
            var e = saved.entry();
            long owned = useBox && boxMinutes >= 0 ? Math.max(0, amounts.getOrDefault(e.id(), 0L) - saved.spent()) : -1;
            double price = pricing && e.syphonable() ? quote.apply(e.id()).orElse(-1) : -1;
            int level = hunting < 0 ? 0 : ShardCatalog.byId(e.id()).map(ShardCatalog.Shard::hunting).orElse(0);
            var row = new Row(e, owned, orders.getOrDefault(e.id(), 0L), Double.isFinite(price) && price > 0 ? price : -1,
                    level > hunting ? level : 0);
            rows.put(e.id(), row);
            if (!e.syphonable()) continue;
            known++;
            boolean listed = focus.equals("all") || e.category().filter(focus::equalsIgnoreCase).isPresent();
            levels += e.level();
            if (e.level() > 0) found++;
            if (row.maxed()) {
                maxed++;
                if (!hideMaxed && listed) ranked.add(row);
                continue;
            }
            if (row.ready()) ready++;
            else if (row.coming()) coming++;
            else if (row.hunting() == 0 && e.need() > 0 && listed) ranked.add(row);
            if (row.buyMax() < 0) unknownNeed = true;
            else shards += row.buyMax();
            if (pricing && row.buyMax() > 0) {
                if (row.unit() < 0) missing.add(e.shard());
                else {
                    hasQuote = true;
                    cost += row.costMax();
                }
            }
        }
        Comparator<Row> order = switch (sort) {
            case "name" -> (a, b) -> 0;
            case "level" -> Comparator.comparingInt(r -> r.entry.level());
            case "max" -> Comparator.comparingLong(r -> sortable(r.costMax()));
            default -> Comparator.comparingLong(r -> sortable(r.costNext()));
        };
        ranked.sort(Comparator.comparing(Row::maxed).thenComparing(order)
                .thenComparing(r -> r.entry.name(), String.CASE_INSENSITIVE_ORDER));
        long all = known, levelsMax = known * 10;
        if (book.preferLead(known)) {
            var count = book.found().or(book::maxed);
            if (count.isPresent()) all = count.get().all();
            if (book.found().isPresent()) found = book.found().get().have();
            if (book.maxed().isPresent()) maxed = book.maxed().get().have();
            levelsMax = all * 10;
            if (book.xp().isPresent()) {
                levels = book.xp().get().have();
                levelsMax = book.xp().get().all();
            }
        }
        // A partial price sum is useful, but an entirely unpriced shopping list is never free.
        boolean unknown = unknownNeed || known < all && maxed < all;
        return new AttributePlan(Collections.unmodifiableMap(rows), List.copyOf(ranked), List.copyOf(missing), found, maxed,
                levels, all, levelsMax, ready, coming, unknown && shards == 0 ? -1 : shards,
                pricing && (hasQuote || missing.isEmpty() && !unknown) ? cost : -1,
                market, pricing, useBox, boxMinutes >= 0, boxMinutes);
    }

    private static long sortable(long coins) { return coins < 0 ? Long.MAX_VALUE : coins; }
}
