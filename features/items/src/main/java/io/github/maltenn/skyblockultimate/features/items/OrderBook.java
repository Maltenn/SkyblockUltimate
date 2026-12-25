package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.BuyOrders;
import io.github.maltenn.skyblockultimate.features.items.OrderLore.Expiry;
import io.github.maltenn.skyblockultimate.features.items.OrderLore.OrderLine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Function;

/** Client-thread state. The menu replaces the snapshot, chat only bridges gaps between snapshots. */
final class OrderBook {
    static final long HOUR = 3_600_000;
    static final int LIMIT = 28;
    enum Source { MENU, CHAT }
    enum Rank { UNKNOWN, TOP, TIED, BEATEN }

    static final class Tracked {
        final boolean buy;
        final String product;
        final long amount, placedAt;
        String id = "", owner = "";
        long filled, claimable, progressAt, seenAt, expiresAt, beatenAlertAt = -1;
        double price, best = Double.NaN;
        boolean full, estimated = true, alertedFilled, alertedStale, alertedExpiry;
        /** Set up by this player, by chat. In a co-op the menu lists everybody's orders. */
        boolean placed;
        Rank rank = Rank.UNKNOWN;
        Source source = Source.CHAT;

        Tracked(boolean buy, String product, long amount, double price, long now) {
            this.buy = buy;
            this.product = product;
            this.amount = amount;
            this.price = price;
            placedAt = progressAt = now;
            expiresAt = now + 168 * HOUR;
        }

        boolean matches(boolean side, String name, long count) {
            return buy == side && product.equalsIgnoreCase(name) && amount == count;
        }

        boolean matches(OrderLine line) {
            return matches(line.buy(), line.product(), line.amount())
                    && Math.round(price * 10) == Math.round(line.unitPrice() * 10);
        }

        String side() { return buy ? "buy" : "sell"; }
        long remaining() { return amount - filled; }
        boolean stale(long now, long hours) { return !full && now - progressAt >= hours * HOUR; }
        boolean expiring(long now, long hours) { return !full && hours > 0 && expiresAt - now <= hours * HOUR; }

        void update(OrderLine line, long now) {
            if (line.filled() > filled || line.full() && !full) progressAt = now;
            source = Source.MENU;
            seenAt = now;
            price = line.unitPrice();
            id = line.skyblockId().filter(s -> !s.isBlank()).orElse(id);
            owner = line.owner().orElse("");
            filled = line.filled();
            full = line.full();
            // Claimable is in items on buys, coins on sells.
            claimable = buy ? line.claimItems() : line.claimCoins();
            if (full || line.expiry() == Expiry.EXPIRED) rank = Rank.UNKNOWN;
            if (line.expiry() != Expiry.NONE) {
                estimated = false;
                expiresAt = now + line.countdownMillis();
            }
        }
    }

    final List<Tracked> orders = new ArrayList<>();
    boolean unsure;
    long lastSync = -1;

    List<Tracked> sync(List<OrderLine> lines, long now) {
        // Reserve exact matches before letting an approximation consume a pending setup.
        var next = new ArrayList<Tracked>(Collections.nCopies(lines.size(), null));
        for (int i = 0; i < lines.size(); i++) {
            OrderLine line = lines.get(i);
            var match = orders.stream().filter(o -> o.matches(line)).findFirst();
            if (match.isPresent()) {
                next.set(i, match.get());
                orders.remove(match.get());
            }
        }
        List<Tracked> completed = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            OrderLine line = lines.get(i);
            Tracked order = next.get(i);
            if (order == null) {
                order = orders.stream().filter(o -> o.source == Source.CHAT
                        && o.matches(line.buy(), line.product(), line.amount())).findFirst()
                        .orElseGet(() -> new Tracked(line.buy(), line.product(), line.amount(), line.unitPrice(), now));
                orders.remove(order);
                next.set(i, order);
            }
            if (!order.full && line.full()) completed.add(order);
            order.update(line, now);
        }
        orders.clear();
        orders.addAll(next);
        unsure = false;
        lastSync = now;
        return completed;
    }

    Tracked setup(boolean buy, String product, long amount, double coins, long now) {
        var order = new Tracked(buy, product, amount, coins / amount, now);
        if (orders.size() < LIMIT) orders.add(order);
        else unsure = true;
        return order;
    }

    Tracked filled(boolean buy, String product, long amount, long now) {
        var open = orders.stream().filter(o -> !o.full && o.matches(buy, product, amount))
                .min(Comparator.comparingDouble((Tracked o) -> buy ? -o.price : o.price)
                        .thenComparingLong(o -> o.placedAt));
        if (open.isEmpty()) {
            var existing = orders.stream().filter(o -> o.full && o.matches(buy, product, amount)).findFirst();
            if (existing.isPresent()) return existing.get();
        }
        Tracked order = open.orElseGet(() -> setup(buy, product, amount, Double.NaN, now));
        long delta = order.remaining();
        order.claimable += buy || Double.isNaN(order.price) ? delta : Math.round(delta * order.price);
        order.full = true;
        order.filled = amount;
        order.progressAt = now;
        order.rank = Rank.UNKNOWN;
        return order;
    }

    void claimed(boolean buy, String product, long amount, long now) {
        claimed(buy, product, amount, Double.NaN, Double.NaN, now);
    }

    void claimed(boolean buy, String product, long amount, double coins, double price, long now) {
        claimed(buy, product, amount, coins, 0, price, 0, now);
    }

    /** The steps say how far a shortened number ("202k", "4.8M") may be from the real one; 0 is exact. */
    void claimed(boolean buy, String product, long amount, double coins, double coinStep,
            double price, double priceStep, long now) {
        var match = orders.stream().filter(o -> o.buy == buy && o.product.equalsIgnoreCase(product))
                .filter(o -> !Double.isFinite(price) || !Double.isFinite(o.price)
                        || Math.round(price * 10) == Math.round(o.price * 10) || Math.abs(price - o.price) < priceStep)
                .min(Comparator.comparingInt((Tracked o) -> o.claimable > 0 && o.amount == amount ? 0
                        : o.claimable > 0 ? 1 : o.amount == amount ? 2 : 3)
                        .thenComparingDouble(o -> Math.abs(price - o.price)));
        if (match.isEmpty()) return;
        Tracked order = match.get();
        // Chat may reveal additional fills since the last menu reading. A sale's payout
        // can be net of tax, so compare the quantity as well as the coin amount.
        boolean inItems = buy || !Double.isFinite(order.price);
        long available = inItems ? order.claimable : Math.round(order.claimable / order.price);
        // The payout the menu showed, claimed whole: the tax missing from it is not another fill.
        if (!inItems && Math.abs(coins - order.claimable) <= Math.max(1, coinStep)) available = amount;
        if (!order.full && amount > available) {
            order.filled += Math.min(order.remaining(), amount - available);
            order.progressAt = now;
            order.full = order.filled == order.amount;
        }
        long taken = inItems ? amount : Math.round(Double.isFinite(coins) ? coins : amount * order.price);
        order.claimable = amount >= available ? 0 : Math.max(0, order.claimable - taken);
        if (order.full && order.claimable == 0) orders.remove(order);
    }

    void cancelledSell(String product, long amount) {
        orders.stream().filter(o -> !o.buy && !o.full && o.product.equalsIgnoreCase(product)
                && o.remaining() == amount).findFirst().ifPresentOrElse(orders::remove, () -> unsure = true);
    }

    void cancelledBuy(double coins) {
        var matches = orders.stream().filter(o -> o.buy && !o.full
                && Math.abs(o.remaining() * o.price - coins) <= coins * .01).toList();
        if (matches.size() == 1) orders.remove(matches.getFirst());
        else unsure = true;
    }

    void flipped(String product, long amount, long now) {
        orders.stream().filter(o -> o.full && o.matches(true, product, amount)).findFirst().ifPresentOrElse(o -> {
            orders.remove(o);
            setup(false, product, amount, Double.NaN, now).id = o.id;
        }, () -> unsure = true);
    }

    List<Tracked> checkPrices(Function<String, OptionalDouble> topBuy,
            Function<String, OptionalDouble> lowestOffer, long now) {
        List<Tracked> entered = new ArrayList<>();
        for (Tracked o : orders) {
            if (o.full || o.id.isBlank() || !Double.isFinite(o.price) || now >= o.expiresAt) continue;
            double best = (o.buy ? topBuy : lowestOffer).apply(o.id).orElse(Double.NaN);
            if (!Double.isFinite(best) || best <= 0) continue;
            o.best = best;
            double gap = o.buy ? best - o.price : o.price - best;
            Rank rank = gap > 1e-9 ? Rank.BEATEN : gap < -1e-9 ? Rank.TOP : Rank.TIED;
            if (rank == Rank.BEATEN && o.rank != rank) entered.add(o);
            o.rank = rank;
        }
        return entered;
    }

    /** Own buy orders with items still to collect. After its time an order only holds what was filled. */
    List<BuyOrders.Order> buying(long now) {
        return orders.stream().filter(o -> o.buy && (o.placed || o.owner.isEmpty()))
                .map(o -> new BuyOrders.Order(o.id, o.product,
                        o.claimable + (o.full || now >= o.expiresAt ? 0 : o.remaining())))
                .filter(o -> o.amount() > 0).toList();
    }

    record Totals(long open, long claimable, long beaten, long stale, long coins, long offers) {}

    Totals totals(long now, long hours) {
        long claimable = 0, beaten = 0, stale = 0;
        double coins = 0, offers = 0;
        for (Tracked o : orders) {
            if (o.claimable > 0) claimable++;
            if (o.rank == Rank.BEATEN) beaten++;
            if (o.stale(now, hours)) stale++;
            if (!Double.isFinite(o.price)) continue;
            if (o.buy) coins += o.remaining() * o.price;
            else offers += o.remaining() * o.price;
        }
        return new Totals(orders.size(), claimable, beaten, stale, Math.round(coins), Math.round(offers));
    }
}
