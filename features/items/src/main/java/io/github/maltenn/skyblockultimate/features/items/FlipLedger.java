package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

final class FlipLedger {
    record Open(boolean buy, String item, long amount, double unit, long done, double expected, long at) {
        long left() { return amount - done; }
    }
    record Lot(String item, long amount, double unit, long at, boolean approx) {
        double cost() { return amount * unit; }
    }
    record ItemResult(String item, long sold, double cost, double revenue, double tax) {
        double profit() { return revenue - cost; }
        ItemResult plus(ItemResult other) {
            long count = sold > Long.MAX_VALUE - other.sold ? Long.MAX_VALUE : sold + other.sold;
            return new ItemResult(item, count, cost + other.cost,
                    revenue + other.revenue, tax + other.tax);
        }
    }
    sealed interface Trade permits Purchase, Sale {}
    record Purchase(Lot lot, String kind) implements Trade {}
    record Sale(ItemResult result, String kind, boolean exact, boolean taxKnown, double unmatched) implements Trade {}
    record Quote(double now, double basis, long missing) {}
    private record Taken(long amount, double cost, boolean exact) {}

    final List<Open> orders = new ArrayList<>();
    final List<Lot> lots = new ArrayList<>();
    final Map<String, ItemResult> totals = new LinkedHashMap<>();
    final Map<String, ItemResult> session = new LinkedHashMap<>();
    FlipCrafts crafts = FlipCrafts.NONE;
    double readRate;
    boolean unsure;
    boolean approximate;
    boolean unknownTax;
    boolean unknownTotalTax;
    long lastSale = -1;

    double rate(long setting) {
        return readRate > 0 ? readRate : setting / 10000.0;
    }

    void reset(boolean all) {
        session.clear();
        approximate = unknownTax = false;
        lastSale = -1;
        if (all) {
            lots.clear();
            orders.clear();
            totals.clear();
            unsure = unknownTotalTax = false;
        }
    }

    /** Takes over what belongs to the running session and is not saved. */
    void resume(FlipLedger earlier) {
        session.putAll(earlier.session);
        approximate = earlier.approximate;
        unknownTax = earlier.unknownTax;
        lastSale = earlier.lastSale;
    }

    private static boolean abbreviated(String text) {
        return "kKmMbB".indexOf(text.charAt(text.length() - 1)) >= 0;
    }

    Trade apply(TextMatch line, long now, double rate, boolean instantBuys, boolean instantSales) {
        var p = line.pattern();
        if (p == OrderPatterns.BUY_CANCEL) {
            double refund = OrderPatterns.number(line.group("coins"));
            if (refund > 0) {
                var fits = orders.stream().filter(o -> o.buy && Math.abs(o.left() * o.unit - refund)
                        <= refund * .01).toList();
                if (fits.size() == 1) orders.remove(fits.getFirst());
                else unsure = true;
            }
            return null;
        }
        String item = line.group("item");
        double quantity = OrderPatterns.number(line.group("amount"));
        long amount = (long) quantity;
        if (amount <= 0 || amount != quantity || item.isBlank()) return null;
        if (p == OrderPatterns.SELL_CANCEL) {
            orders.stream().filter(o -> !o.buy && o.item.equals(item) && o.left() == amount)
                    .findFirst().ifPresent(orders::remove);
            return null;
        }
        if (p == OrderPatterns.FLIP) {
            double expected = OrderPatterns.number(line.group("profit"));
            if (expected == 0) return null;
            var buy = orders.stream().filter(o -> o.buy && o.item.equals(item))
                    .min(Comparator.comparing(o -> o.amount != amount)).orElse(null);
            if (buy == null) {
                unsure = true;
                return null;
            }
            orders.remove(buy);
            open(new Open(false, item, amount, 0, 0, expected, now));
            return purchase(new Lot(item, amount, buy.unit, now, false), "flip");
        }
        String text = line.group("coins");
        double coins = OrderPatterns.number(text);
        double unit = coins / amount;
        if (unit < 1e-100) return null;
        if (p == OrderPatterns.SETUP) {
            if (!line.group("side").equalsIgnoreCase("Buy Order")) {
                // Earlier offers have their own share of the stock.
                crafts.cover(lots, item, DepthBook.sum(amount, offered(item)), now);
            }
            open(new Open(line.group("side").equalsIgnoreCase("Buy Order"), item, amount, unit, 0, 0, now));
            return null;
        }
        if (p == BazaarLimitPatterns.INSTANT) {
            if (line.group("kind").equalsIgnoreCase("Bought")) {
                return instantBuys ? purchase(new Lot(item, amount, unit, now, false), "instant") : null;
            }
            return instantSales ? sell(item, amount, coins * (1 - rate), coins * rate, true, "instant", now) : null;
        }
        String each = line.group("price");
        double price = OrderPatterns.number(each);
        if (price < 1e-100) return null;
        boolean buy = p == OrderPatterns.BUY_CLAIM;
        var order = orders.stream().filter(o -> o.buy == buy && o.item.equals(item)
                && (o.unit == 0 || Math.round(o.unit * 10) == Math.round(price * 10)))
                .min(Comparator.comparing(o -> o.unit == 0)).orElse(null);
        if (order != null) {
            if (amount >= order.left()) orders.remove(order);
            else orders.set(orders.indexOf(order), new Open(buy, item, order.amount, order.unit,
                    order.done + amount, order.expected, order.at));
        }
        if (buy) {
            if (abbreviated(text)) unit = order == null ? price : order.unit;
            boolean approx = abbreviated(text) && order == null && abbreviated(each);
            return purchase(new Lot(item, amount, unit, now, approx), "order");
        }
        double gross = amount * price;
        double gap = gross - coins;
        boolean known = !abbreviated(text) && !abbreviated(each) && gap > Math.ulp(gross) && gap <= gross * .06;
        return sell(item, amount, coins, known ? gap : 0, known, "offer", now);
    }

    private void open(Open order) {
        if (orders.size() == 40) {
            orders.removeFirst();
            unsure = true;
        }
        orders.add(order);
    }

    private Purchase purchase(Lot lot, String kind) {
        for (int i = 0; i < lots.size(); i++) {
            var old = lots.get(i);
            if (old.item.equals(lot.item) && old.unit == lot.unit && old.amount <= Long.MAX_VALUE - lot.amount) {
                lots.set(i, new Lot(old.item, old.amount + lot.amount, old.unit, old.at, old.approx || lot.approx));
                return new Purchase(lot, kind);
            }
        }
        if (lots.size() == 200) {
            lots.removeFirst();
            unsure = true;
        }
        lots.add(lot);
        return new Purchase(lot, kind);
    }

    // Expected profit consumes a private copy so overlapping offers cannot reuse the same stock.
    private static Taken take(List<Lot> stock, String item, long amount) {
        long left = amount;
        double cost = 0;
        boolean exact = true;
        var iterator = stock.listIterator();
        while (left > 0 && iterator.hasNext()) {
            var lot = iterator.next();
            if (!lot.item.equals(item)) continue;
            long used = Math.min(left, lot.amount);
            left -= used;
            cost += used * lot.unit;
            exact &= !lot.approx;
            if (used == lot.amount) iterator.remove();
            else iterator.set(new Lot(item, lot.amount - used, lot.unit, lot.at, lot.approx));
        }
        return new Taken(amount - left, cost, exact);
    }

    private long offered(String item) {
        return orders.stream().filter(o -> !o.buy && o.item.equals(item)).mapToLong(Open::left).reduce(0, DepthBook::sum);
    }

    private Sale sell(String item, long amount, double coins, double tax, boolean known, String kind, long now) {
        crafts.cover(lots, item, amount, now);
        var used = take(lots, item, amount);
        double share = (double) used.amount / amount;
        var result = new ItemResult(item, used.amount, used.cost, coins * share, tax * share);
        if (used.amount > 0) {
            lastSale = now;
            approximate |= !used.exact;
            unknownTax |= !known;
            unknownTotalTax |= !known;
            session.merge(item, result, ItemResult::plus);
            totals.merge(item, result, ItemResult::plus);
            while (totals.size() > 40) {
                var smallest = totals.values().stream().filter(r -> !r.item.equals("Other"))
                        .min(Comparator.comparingDouble(r -> Math.abs(r.profit()))).orElseThrow();
                totals.remove(smallest.item);
                totals.merge("Other", new ItemResult("Other", smallest.sold, smallest.cost,
                        smallest.revenue, smallest.tax), ItemResult::plus);
            }
        }
        return new Sale(result, kind, used.exact, known, coins * ((double) (amount - used.amount) / amount));
    }

    double expire(long now, long days) {
        double kept = 0;
        if (days > 0) {
            var iterator = lots.iterator();
            while (iterator.hasNext()) {
                var lot = iterator.next();
                if (now - lot.at > days * 86400000L) {
                    kept += lot.cost();
                    iterator.remove();
                }
            }
        }
        return kept;
    }

    double locked() {
        return orders.stream().filter(Open::buy).mapToDouble(o -> o.left() * o.unit).sum();
    }

    double stock() {
        return lots.stream().mapToDouble(Lot::cost).sum();
    }

    double expected(double rate) {
        var available = new ArrayList<>(lots);
        double profit = 0;
        for (var o : orders) {
            if (o.buy) continue;
            var covered = take(available, o.item, o.left());
            profit += o.unit == 0 ? o.expected * covered.amount / o.amount
                    : covered.amount * o.unit * (1 - rate) - covered.cost;
        }
        return profit;
    }

    Quote quote(double rate, ToDoubleFunction<String> price) {
        double value = 0;
        double basis = 0;
        long missing = 0;
        for (var lot : lots) {
            double unit = price.applyAsDouble(lot.item);
            if (unit > 0 && unit < Long.MAX_VALUE) {
                value += lot.amount * unit * (1 - rate);
                basis += lot.cost();
            } else missing++;
        }
        return new Quote(value, basis, missing);
    }
}
