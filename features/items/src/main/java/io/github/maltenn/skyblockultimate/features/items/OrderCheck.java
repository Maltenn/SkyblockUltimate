package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Reads the confirm page of a Bazaar order and says what it loses against trading at once. An order that
 * is worse than the instant price is nearly always a typed digit too many or too few.
 */
final class OrderCheck {
    /** Bazaar prices older than this are no reason to stop a click. */
    static final Duration FRESH = Duration.ofMinutes(5);

    /** Source: live recording 2026-12-17 (buy side) and BtrBz BazaarMenuClassifier.java (both); VERIFIED for buy orders */
    static final TextPattern TITLE = TextPattern.of("menu.items.bazaar_confirm_order",
            "Confirm (?:Buy Order|Sell Offer)", "Confirm Buy Order", "Confirm Sell Offer");
    /** Source: live recording 2026-12-17 (buy side) and BtrBz OrderInfoParser.java (both); VERIFIED for buy orders */
    static final TextPattern BUTTON = TextPattern.of("menu.items.bazaar_confirm_button",
            "(?<side>Buy Order|Sell Offer)", "Buy Order", "Sell Offer");
    /**
     * Source: live recording 2026-12-17 (buy side) and BtrBz OrderInfoParser.java with its tests (both); VERIFIED for
     * buy orders. A gemstone's icon stays in the lore of a click and is gone in menu lore.
     */
    static final TextPattern GOODS = TextPattern.of("menu.items.bazaar_confirm_goods",
            "(?:Order|Selling): (?<amount>[0-9]{1,3}(?:,[0-9]{3})*|[0-9]{1,9})x (?:[^\\p{L}\\p{N}] )?(?<item>.+)",
            "Order: 12x Enchanted Diamond", "Selling: 5x Summoning Eye", "Order: 71,680x Flawed Topaz Gemstone",
            "Order: 640x \uE01C Flawed Topaz Gemstone", "Order: 4x Bank III");
    private static final TitleMatch CONFIRM = new TitleMatch(TITLE);

    /**
     * @param id the SkyBlock id of the button, which is the product's own item, or empty
     * @param unit coins for one
     * @param line the lore line of the goods, for a tooltip line below it
     */
    record Order(boolean buy, String id, double unit, long amount, String product, int line) {
        double total() { return unit * amount; }
    }

    /** @param loss coins lost against trading now, whole order */
    record Verdict(double loss, String text) {}

    private OrderCheck() {}

    static boolean confirming(String title) {
        return CONFIRM.test(title);
    }

    static Optional<Order> read(String id, String name, List<String> lore) {
        var side = BUTTON.compiled().matcher(name.strip());
        if (!side.matches()) return Optional.empty();
        double unit = 0;
        long amount = 0;
        String product = null;
        int at = -1;
        for (int i = 0; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (unit == 0 && line.startsWith("Price per unit")) {
                var price = OrderPatterns.PRICE.compiled().matcher(line);
                // A short form such as 1.2M is not exact enough to compare.
                if (price.matches() && price.group("price").matches("[0-9,.]+")) {
                    unit = Double.parseDouble(price.group("price").replace(",", ""));
                }
            } else if (product == null && (line.startsWith("Order:") || line.startsWith("Selling:"))) {
                var goods = GOODS.compiled().matcher(line);
                if (goods.matches()) {
                    amount = Long.parseLong(goods.group("amount").replace(",", ""));
                    product = goods.group("item").strip();
                    at = i;
                }
            }
        }
        if (!(unit > 0) || !Double.isFinite(unit) || amount <= 0 || product == null) return Optional.empty();
        return Optional.of(new Order(side.group("side").equals("Buy Order"), id, unit, amount, product, at));
    }

    /** Books and shards share one id, so they go by their name. */
    static Optional<String> product(Order order, Prices prices) {
        if (traded(order.id(), prices)) return Optional.of(order.id());
        return prices.idForName(order.product()).filter(id -> traded(id, prices))
                .or(() -> ProductNames.find(order.product(), id -> traded(id, prices)));
    }

    private static boolean traded(String id, Prices prices) {
        return prices.bazaarBuy(id).isPresent() || prices.bazaarSell(id).isPresent();
    }

    /** Empty for an ordinary order, an unknown product and prices that are old or missing. */
    static Optional<Verdict> judge(Order order, Prices prices, long percent, long minLoss, Instant now) {
        var updated = prices.bazaarUpdated();
        if (updated.isEmpty() || Duration.between(updated.get(), now).compareTo(FRESH) > 0) return Optional.empty();
        var id = product(order, prices);
        if (id.isEmpty()) return Optional.empty();
        var book = prices.bazaarBook(id.get());
        double mine = order.total();
        if (order.buy()) {
            var instant = through(book.map(BazaarBook::sellOffers).orElse(List.of()), prices.bazaarBuy(id.get()), order);
            if (instant.isEmpty()) return Optional.empty();
            double loss = mine - instant.getAsDouble();
            return loss >= Math.max(1, minLoss) && mine * 100 > instant.getAsDouble() * (100 + percent)
                    ? Optional.of(new Verdict(loss, "costs " + Format.coins(loss) + " more than buying now")) : Optional.empty();
        }
        var instant = through(book.map(BazaarBook::buyOrders).orElse(List.of()), prices.bazaarSell(id.get()), order);
        if (instant.isEmpty()) return Optional.empty();
        double loss = instant.getAsDouble() - mine;
        return loss >= Math.max(1, minLoss) && mine * 100 < instant.getAsDouble() * (100 - percent)
                ? Optional.of(new Verdict(loss, "gives " + Format.coins(loss) + " less than selling now")) : Optional.empty();
    }

    /**
     * What the order's amount trades for at once, level by level. Beyond the known depth the rest counts at the
     * order's own price where that is the worse one, so the loss is never overstated.
     */
    static OptionalDouble through(List<BazaarBook.Level> levels, OptionalDouble top, Order order) {
        if (levels.isEmpty()) {
            return top.isPresent() && top.getAsDouble() > 0
                    ? OptionalDouble.of(top.getAsDouble() * order.amount()) : OptionalDouble.empty();
        }
        double coins = 0;
        long left = order.amount();
        double last = 0;
        for (var level : levels) {
            long take = Math.min(left, level.amount());
            coins += take * level.pricePerUnit();
            last = level.pricePerUnit();
            left -= take;
            if (left == 0) break;
        }
        double rest = order.buy() ? Math.max(last, order.unit()) : Math.min(last, order.unit());
        return OptionalDouble.of(coins + left * rest);
    }
}
