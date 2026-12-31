package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;

record ShopRates(List<Row> rows, Map<Unit, Row> best, boolean npc) {
    static final String NPC = "npc";

    /**
     * @param value what selling the reward pays
     * @param costs coins of each material that has a price, in the order of the entry
     */
    record Row(ShopBook.Entry entry, long seen, OptionalDouble value, OptionalDouble rate, String missing,
               List<Double> costs) {
        Row(ShopBook.Entry entry, long seen, OptionalDouble value, OptionalDouble rate, String missing) {
            this(entry, seen, value, rate, missing, List.of());
        }

        Unit unit() { return entry.unit(); }
        Optional<Long> buys(ShopWallet wallet) {
            return wallet.get(unit()).filter(n -> entry.amount() > 0).map(n -> n / entry.amount());
        }
        Optional<Long> shortage(ShopWallet wallet) {
            return wallet.get(unit()).filter(n -> n < entry.amount()).map(n -> entry.amount() - n);
        }
    }

    static ShopRates price(ShopBook book, Prices prices, String mode, long tax, double claim) {
        boolean npc = mode.equals(NPC) || prices.valuation() == Valuation.NPC;
        var rows = new ArrayList<Row>();
        for (var sheet : book.all().values()) {
            for (var entry : sheet.entries()) rows.add(quote(entry, sheet.seen(), prices, mode, npc, tax, claim));
        }
        rows.sort(Comparator.comparingDouble((Row r) -> r.rate.orElse(Double.NEGATIVE_INFINITY))
                .reversed().thenComparing(r -> r.entry.name()));
        var best = new EnumMap<Unit, Row>(Unit.class);
        for (var row : rows) if (row.rate.orElse(0) > 0) best.putIfAbsent(row.unit(), row);
        return new ShopRates(List.copyOf(rows), Map.copyOf(best), npc);
    }

    private static Row quote(ShopBook.Entry e, long seen, Prices prices, String mode, boolean npc,
                             long tax, double claim) {
        var none = OptionalDouble.empty();
        if (!e.readable()) return new Row(e, seen, none, none, "");
        var value = resale(e.key(), Math.max(1, e.count()), prices, mode.equals("offer"), npc, tax, claim);
        if (value.isEmpty()) return new Row(e, seen, none, none, "");
        double extras = e.coins();
        var costs = new ArrayList<Double>();
        for (var material : e.materials()) {
            var id = material.id().or(() -> prices.idForName(material.name()));
            // Materials count at what selling them would leave, as the Resale card beside this one does.
            var cost = id.map(key -> npc ? prices.worthOf(key) : resale(key, 1, prices, mode.equals("offer"), false, tax, claim))
                    .orElse(none);
            if (cost.isEmpty()) return new Row(e, seen, value, none, material.name());
            costs.add(cost.getAsDouble() * material.amount());
            extras += costs.getLast();
        }
        return new Row(e, seen, value, OptionalDouble.of((value.getAsDouble() - extras) / e.amount()), "", List.copyOf(costs));
    }

    /** What selling the stack pays, so that this card agrees with Resale beside the same menu. */
    static OptionalDouble resale(String key, int count, Prices prices, boolean offer, boolean npc, long tax,
                                         double claim) {
        if (prices.valuation() == Valuation.NPC) return times(prices.worthOf(key), count);
        if (npc) return times(prices.npcSell(key), count);
        var bazaar = offer ? prices.bazaarBuy(key) : OptionalDouble.empty();
        if (bazaar.isEmpty()) bazaar = prices.bazaarSell(key);
        if (bazaar.isPresent()) return times(bazaar, count * (1 - tax / 10000.0));
        var bin = prices.lowestBin(key);
        var median = prices.averageBin(key, 1);
        // One overpriced listing must not win. An offer can wait for the usual price.
        var auction = bin.isEmpty() || median.isPresent() && (offer || median.getAsDouble() < bin.getAsDouble())
                ? median : bin;
        return auction.isPresent() ? OptionalDouble.of(AuctionFees.afterBin(auction.getAsDouble() * count, claim))
                : times(prices.npcSell(key), count);
    }

    private static OptionalDouble times(OptionalDouble price, double factor) {
        return price.isPresent() ? OptionalDouble.of(price.getAsDouble() * factor) : price;
    }

    Optional<Double> worth(Unit unit, ShopWallet wallet) {
        var row = best.get(unit);
        return row == null ? Optional.empty() : wallet.get(unit).map(n -> n * row.rate.orElseThrow());
    }

    Optional<Double> total(ShopWallet wallet, Unit... units) {
        return Arrays.stream(units).flatMap(u -> worth(u, wallet).stream()).reduce(Double::sum);
    }

    List<Unit> order(Kind shop, ShopWallet wallet) {
        return Arrays.stream(Unit.values()).filter(u -> u.shop == shop)
                .sorted(Comparator.comparingDouble((Unit u) -> worth(u, wallet).orElse(-1d)).reversed()
                        .thenComparing(u -> wallet.get(u).isEmpty())).toList();
    }

    long affordable(Kind shop, ShopWallet wallet) {
        return rows.stream().filter(r -> r.unit().shop == shop && r.rate.orElse(0) > 0
                && r.buys(wallet).orElse(0L) > 0).count();
    }
}
