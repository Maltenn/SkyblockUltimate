package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;

record CouponRates(List<Row> rows, OptionalDouble sell, OptionalLong owned, boolean npc, boolean offer,
                   int noResale, int unread) {
    record Row(String name, OptionalDouble rate, String missing, boolean auction, boolean slow,
               long buys, long need, SkyblockItem item, List<String> breakdown) {
        boolean affordable() { return buys > 0 && rate.orElse(0) > 0; }
    }

    Optional<Row> best() { return rows.stream().filter(r -> r.rate.isPresent()).findFirst(); }
    Optional<Row> affordableBest() { return rows.stream().filter(Row::affordable).findFirst(); }
    long affordable() { return rows.stream().filter(Row::affordable).count(); }

    static CouponRates price(CouponRead page, Prices prices, boolean offer, long tax, double claim, OptionalLong owned) {
        boolean npc = prices.valuation() == Valuation.NPC;
        double net = 1 - tax / 10000.0;
        var sell = npc ? OptionalDouble.empty() : bazaar(prices, page.id(), offer, net);
        var rows = new ArrayList<Row>();
        for (var trade : page.trades()) {
            var item = trade.item();
            if (trade.bound() || item.count() <= 0) continue;
            var key = key(item, prices);
            if (key.isEmpty()) continue;
            var value = npc ? prices.worthOf(item.id()) : bazaar(prices, key, offer, net);
            boolean market = !npc && value.isPresent();
            boolean auction = false;
            if (!npc && !market) {
                var bin = prices.lowestBin(key);
                var median = prices.averageBin(key, 1);
                value = bin.isPresent() && median.isPresent()
                        ? OptionalDouble.of(Math.min(bin.getAsDouble(), median.getAsDouble()))
                        : bin.isPresent() ? bin : median;
                auction = value.isPresent();
                if (!auction) value = prices.npcSell(item.id());
            }
            if (!(value.orElse(0) > 0)) continue;
            // Auction rates depend on what the whole stack is listed for.
            double resale = value.orElseThrow() * item.count();
            if (auction) resale = AuctionFees.afterBin(resale, claim);
            double proceeds = resale - trade.coins();
            var details = new ArrayList<String>();
            details.add("Resale ×" + item.count() + " · " + coins(resale));
            details.add("Price · " + trade.coupons() + " coupons");
            if (trade.coins() > 0) details.add("Coins · −" + coins(trade.coins()));
            String missing = "";
            for (var extra : trade.materials()) {
                var id = prices.idForName(extra.name());
                var cost = id.map(k -> purchase(prices, k, npc)).orElse(OptionalDouble.empty());
                if (!(cost.orElse(0) > 0)) {
                    missing = extra.name();
                    details.add(extra.name() + " ×" + extra.amount() + " · no price");
                    continue;
                }
                double amount = cost.orElseThrow() * extra.amount();
                details.add(extra.name() + " ×" + extra.amount() + " · −" + coins(amount));
                proceeds -= amount;
            }
            long buys = trade.available() ? owned.orElse(0) / trade.coupons() : 0;
            long need = owned.isPresent() ? Math.max(0, trade.coupons() - owned.getAsLong()) : 0;
            if (need > 0) details.add("Missing · " + need + " coupons");
            boolean slow = market && buys > 0 && prices.bazaarBook(key)
                    .map(book -> buys > capacity(book, offer) / item.count()).orElse(false);
            var rate = missing.isEmpty() ? OptionalDouble.of(proceeds / trade.coupons()) : OptionalDouble.empty();
            if (rate.isPresent()) {
                details.add("Profit per purchase · " + coins(proceeds));
                details.add("Profit per coupon · " + coins(rate.getAsDouble()));
            }
            rows.add(new Row(item.name(), rate, missing, auction, slow, buys, need, item, List.copyOf(details)));
        }
        rows.sort(Comparator.comparingDouble((Row row) -> row.rate.orElse(Double.NEGATIVE_INFINITY)).reversed());
        return new CouponRates(List.copyOf(rows), sell, owned, npc, offer, page.trades().size() - rows.size(), page.unread());
    }

    private static String coins(double amount) {
        if (Math.abs(amount) >= 100) return String.format(java.util.Locale.US, "%,.0f", amount).replace('-', '−');
        return java.math.BigDecimal.valueOf(amount).setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString().replace('-', '−');
    }

    private static String key(SkyblockItem item, Prices prices) {
        if (!item.id().startsWith("ATTRIBUTE_SHARD") && !item.id().equals("SHARD")) return prices.priceKey(item);
        // A bare attribute label cannot identify a Bazaar product.
        var match = BoxPatterns.NAME.compiled().matcher(item.name());
        if (!match.matches() || !item.name().startsWith(match.group("name") + " Shard")) return "";
        return ShardIds.productId(match.group("name"));
    }

    private static OptionalDouble purchase(Prices prices, String key, boolean npc) {
        if (npc) return prices.worthOf(key);
        var buy = prices.bazaarBuy(key);
        return buy.isPresent() ? buy : prices.lowestBin(key);
    }

    private static OptionalDouble bazaar(Prices prices, String key, boolean offer, double net) {
        var gross = offer ? prices.bazaarBuy(key) : prices.bazaarSell(key);
        return gross.orElse(0) > 0 ? OptionalDouble.of(gross.orElseThrow() * net) : OptionalDouble.empty();
    }

    private static long capacity(BazaarBook book, boolean offer) {
        if (offer) return book.instantBuysWeek() / 7;
        return book.buyOrders().stream().mapToLong(BazaarBook.Level::amount).sum();
    }
}
