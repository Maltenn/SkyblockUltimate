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

/**
 * Bazaar order status (roadmap M2, economy 3): in the Bazaar's order list, filled orders get a
 * green tint and orders someone has outbid (buy) or undercut (sell) a red one, with a tooltip line
 * saying which and the current best price.
 *
 * <p>Observed order items named {@code BUY <item>} / {@code SELL <item>} with lore lines
 * {@code Order amount: 64x}, {@code Filled: 32/64 (50%)} and {@code Price per unit: 5.1 coins}, as
 * the reference mods read them; to be confirmed with a recording.
 */
@RegisterFeature(id = "items.bazaar_orders")
public final class BazaarOrders implements Feature {
    static final int FILLED_TINT = 0x6055FF55;
    static final int OUTBID_TINT = 0x60FF5555;

    /** The words' colour alone does not tell the two apart for everyone, so each has a mark in the corner. */
    static final Optional<SlotDecoration> FILLED =
            Optional.of(SlotDecoration.highlight(FILLED_TINT).withCorner("✔", TooltipLine.GREEN));
    static final Optional<SlotDecoration> OUTBID =
            Optional.of(SlotDecoration.highlight(OUTBID_TINT).withCorner("!", TooltipLine.RED));

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        context.own(context.service(SlotOverlays.class).add(context.featureId(), (item, menu) ->
                OrderLore.read(item).flatMap(order -> tint(item, order, prices))));
        context.own(context.service(Tooltips.class).add(context.featureId(), item ->
                OrderLore.read(item).map(order -> lines(item, order, prices)).orElse(List.of())));
    }

    /** The best competing price: the top buy order for a buy order, the lowest sell offer for a sell order. */
    static OptionalDouble best(SkyblockItem item, OrderLore.OrderLine order, Prices prices) {
        String own = prices.priceKey(item);
        // A book in this menu may not say which enchantment it holds; its name does.
        String key = OrderLore.exact(own) ? own : prices.idForName(order.product()).orElse(own);
        return order.buy() ? prices.bazaarSell(key) : prices.bazaarBuy(key);
    }

    static boolean beaten(OrderLore.OrderLine order, OptionalDouble best) {
        if (best.isEmpty()) {
            return false;
        }
        return order.buy() ? best.getAsDouble() > order.unitPrice() + 1e-9 : best.getAsDouble() < order.unitPrice() - 1e-9;
    }

    static Optional<SlotDecoration> tint(SkyblockItem item, OrderLore.OrderLine order, Prices prices) {
        if (order.full()) {
            return FILLED;
        }
        return beaten(order, best(item, order, prices)) ? OUTBID : Optional.empty();
    }

    static List<TooltipLine> lines(SkyblockItem item, OrderLore.OrderLine order, Prices prices) {
        if (order.full()) {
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
