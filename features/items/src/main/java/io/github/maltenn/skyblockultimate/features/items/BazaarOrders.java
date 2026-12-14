package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bazaar order status (roadmap M2, economy 3): in the Bazaar's order list, filled orders get a
 * green tint and orders someone has outbid (buy) or undercut (sell) a red one, with a tooltip line
 * saying which and the current best price.
 *
 * <p>Unverified wording: order items named {@code BUY <item>} / {@code SELL <item>} with lore lines
 * {@code Order amount: 64x}, {@code Filled: 32/64 (50%)} and {@code Price per unit: 5.1 coins}, as
 * the reference mods read them; to be confirmed with a recording.
 */
@RegisterFeature(id = "items.bazaar_orders")
public final class BazaarOrders implements Feature {
    static final int FILLED_TINT = 0x6055FF55;
    static final int OUTBID_TINT = 0x60FF5555;
    private static final Pattern NAME = Pattern.compile("^(BUY|SELL) (.+)$");
    private static final Pattern FILLED = Pattern.compile("^Filled: ([\\d,]+)/([\\d,]+).*$");
    private static final Pattern PRICE = Pattern.compile("^Price per unit: ([\\d,.]+) coins?$");

    /** One order as its menu item shows it. */
    record Order(boolean buy, long filled, long amount, double price) {
        boolean complete() {
            return amount > 0 && filled >= amount;
        }
    }

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        context.own(context.service(SlotOverlays.class).add(context.featureId(), (item, menu) ->
                order(item).flatMap(order -> tint(item, order, prices))));
        context.own(context.service(Tooltips.class).add(context.featureId(), item ->
                order(item).map(order -> lines(item, order, prices)).orElse(List.of())));
    }

    static Optional<Order> order(SkyblockItem item) {
        Matcher name = NAME.matcher(item.name().strip());
        if (!name.matches()) {
            return Optional.empty();
        }
        long filled = -1;
        long amount = -1;
        double price = -1;
        for (String raw : item.lore()) {
            String line = raw.strip();
            Matcher f = FILLED.matcher(line);
            if (f.matches()) {
                filled = Long.parseLong(f.group(1).replace(",", ""));
                amount = Long.parseLong(f.group(2).replace(",", ""));
            }
            Matcher p = PRICE.matcher(line);
            if (p.matches()) {
                price = Double.parseDouble(p.group(1).replace(",", ""));
            }
        }
        if (price < 0 || amount < 0) {
            return Optional.empty();
        }
        return Optional.of(new Order(name.group(1).equals("BUY"), filled, amount, price));
    }

    /** The best competing price: the top buy order for a buy order, the lowest sell offer for a sell order. */
    static OptionalDouble best(SkyblockItem item, Order order, Prices prices) {
        String key = prices.priceKey(item);
        return order.buy() ? prices.bazaarSell(key) : prices.bazaarBuy(key);
    }

    static boolean beaten(Order order, OptionalDouble best) {
        if (best.isEmpty()) {
            return false;
        }
        return order.buy() ? best.getAsDouble() > order.price() + 1e-9 : best.getAsDouble() < order.price() - 1e-9;
    }

    private static Optional<SlotDecoration> tint(SkyblockItem item, Order order, Prices prices) {
        if (order.complete()) {
            return Optional.of(SlotDecoration.highlight(FILLED_TINT));
        }
        return beaten(order, best(item, order, prices)) ? Optional.of(SlotDecoration.highlight(OUTBID_TINT))
                : Optional.empty();
    }

    static List<TooltipLine> lines(SkyblockItem item, Order order, Prices prices) {
        if (order.complete()) {
            return List.of(new TooltipLine("Filled: ready to claim", TooltipLine.GREEN));
        }
        OptionalDouble best = best(item, order, prices);
        if (beaten(order, best)) {
            return List.of(new TooltipLine((order.buy() ? "Outbid: best buy order " : "Undercut: best sell offer ")
                    + Format.coins(best.getAsDouble()), TooltipLine.RED));
        }
        return best.isPresent() ? List.of(new TooltipLine("Still the best price", TooltipLine.GREEN)) : List.of();
    }
}
