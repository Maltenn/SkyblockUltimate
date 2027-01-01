package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a whole day's amount costs and brings, not only the first item: it goes through the offers and orders that are
 * there. Auctions are left out, because nothing tells how many of an item they sell. Good for one look at the prices.
 */
final class SkillMarket {
    /** The part of a day's trade one player can take before the price moves; the minion planner uses the same. */
    static final double SHARE = MinionPlans.SLOW;

    final boolean npc;
    final boolean order;
    private final Prices prices;
    private final Recipes recipes;
    private final SaleFees fees;
    private final long stock;
    private final Map<String, Optional<BazaarBook>> books = new HashMap<>();
    private final Map<String, Double> shops = new HashMap<>();

    /**
     * @param stock what an NPC sells of one item a day
     * @param order buys by buy order instead of at once
     */
    SkillMarket(Prices prices, Recipes recipes, SaleFees fees, long stock, boolean order) {
        this.prices = prices;
        this.recipes = recipes;
        this.fees = fees;
        this.stock = stock;
        this.order = order;
        npc = prices.valuation() == Valuation.NPC;
    }

    private Optional<BazaarBook> book(String id) { return books.computeIfAbsent(id, prices::bazaarBook); }

    double npcSell(String id) { return Math.max(0, prices.npcSell(id).orElse(0)); }

    private double shop(String id) {
        return shops.computeIfAbsent(id, key -> recipes.producing(key).stream()
                .filter(r -> r.kind() == RecipeKind.NPC_SHOP && r.inputs().isEmpty() && r.coins() > 0)
                .mapToDouble(r -> (double) r.coins() / r.outputs().getFirst().count()).min().orElse(0));
    }

    private double bazaar(String id) { return (order ? prices.bazaarSell(id) : prices.bazaarBuy(id)).orElse(0); }

    /** On Ironman the price of a material is what an NPC would have paid for it. NaN when it has none. */
    double buy(String id, double count) {
        if (npc) {
            double each = npcSell(id) > 0 ? npcSell(id) : shop(id);
            return each > 0 ? each * count : Double.NaN;
        }
        double each = bazaar(id);
        if (each <= 0) return shop(id) > 0 ? shop(id) * count : Double.NaN;
        if (order) return each * count;
        return through(book(id).map(BazaarBook::sellOffers).orElse(List.of()), each, count, 0);
    }

    /** How many of an item one player can get in a day without moving its price, NaN when nobody knows. */
    double supply(String id) {
        if (npc) return Double.POSITIVE_INFINITY;
        if (bazaar(id) <= 0) return stock;
        return book(id).map(b -> (order ? b.instantSellsWeek() : b.instantBuysWeek()) / 7.0 * SHARE).orElse(Double.NaN);
    }

    /** Whether an NPC pays at least as much as the Bazaar at once. */
    boolean toNpc(String id) { return npc || npcSell(id) >= fees.afterBazaar(prices.bazaarSell(id).orElse(0)); }

    /** What an amount brings today: the Bazaar's orders as long as they beat an NPC, who takes the rest. */
    double sell(String id, double count) {
        if (toNpc(id)) return npcSell(id) * count;
        double floor = npcSell(id) / fees.afterBazaar(1);
        return fees.afterBazaar(through(book(id).map(BazaarBook::buyOrders).orElse(List.of()),
                prices.bazaarSell(id).orElse(0), count, floor));
    }

    double demand(String id) {
        if (toNpc(id)) return npcSell(id) > 0 ? NpcLimit.LIMIT / npcSell(id) : 0;
        return book(id).map(b -> b.instantSellsWeek() / 7.0 * SHARE).orElse(Double.NaN);
    }

    /** @param each for all of it when no level is known, or for what lies behind the last known one if that is worse */
    private static double through(List<BazaarBook.Level> levels, double each, double count, double floor) {
        double sum = 0, left = count, last = each;
        for (var level : levels) {
            if (left <= 0 || level.pricePerUnit() < floor) break;
            double taken = Math.min(left, level.amount());
            sum += taken * level.pricePerUnit();
            left -= taken;
            last = level.pricePerUnit();
        }
        return left <= 0 ? sum : sum + left * (floor > 0 ? floor : last);
    }
}
