package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Crafts that pay: what to buy, craft and sell again, sold on the Bazaar, after tax. Only there somebody counts
 * what really changes hands: an Auction House price says what sellers hope for, not that anybody buys. So nothing here is
 * sold at auction; a material may be bought there.
 *
 * <p>Bought and sold at once, the coins are what the open orders pay, level by level, so one odd offer counts for the few items
 * it holds. With orders and offers both sides wait for others, so a player gets a tenth of a day's trade, and a price
 * with a wide gap or above its usual one is not believed.
 */
final class RecipeBookProfit {
    /** The part of a day's trade one player gets without moving the price. */
    static final double SHARE = 0.1;
    /** One order of each material, and one offer: the Bazaar takes no more in one (docs/game/guides/trading.md). */
    static final long ORDER = 71_680;
    /** Prices are up to five minutes old: what brings less than this on its cost may be gone already. */
    static final double MARGIN = 0.02;
    /** Not worth the clicks. */
    static final double LEAST = 10_000;
    /** An offer this many times above the best buy order is a hope, not a price. */
    static final double GAP = 2;
    /** A material on the Auction House counts when at least so many are for sale. */
    static final int LISTINGS = 4;
    /** Nobody comes back to the Forge every 30 seconds, as in its own advice. */
    private static final long SHORTEST = 30 * 60;
    private static final Duration DAYS = Duration.ofDays(3);
    private static final int SAMPLES = 6;

    /**
     * @param times how many crafts at most: today's trade, or until the open orders stop paying
     * @param daily how many a player's part of a day's trade allows
     * @param profit for all of them
     * @param cost of all of them
     * @param traded how many of the item change hands a day on the side it is sold to
     * @param seconds in the Forge, else 0
     * @param locked the player lacks a need, or the game said so on the recipe's page
     */
    record Row(Recipe recipe, long times, long daily, double profit, double cost, double traded, long seconds,
               List<AccessoryNeed> needs, boolean locked, boolean orders) implements RecipeBookNow.Listed {
        /** What a slot earns while it runs, and waits until one more can be sold. */
        double hourly() { return profit * 3600 / Math.max(Math.max(SHORTEST, seconds), 86_400.0 / daily); }

        @Override public long shown() { return 1; }

        @Override public List<String> lore() {
            var lore = new ArrayList<String>();
            if (seconds > 0) {
                lore.add("Profit " + Format.coins(hourly()) + " an hour");
                lore.add(Format.coins(profit) + " in " + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)));
                lore.add("Costs " + Format.coins(cost));
            } else {
                lore.add((orders ? "Profit up to " : "Profit ") + Format.coins(profit) + (times == 1 ? "" : " with " + String.format(java.util.Locale.ROOT, "%,d", times) + " crafts"));
                lore.add((times == 1 ? "Costs " : "Each costs ") + Format.coins(cost / times)
                        + (times == 1 ? "" : ", profit " + Format.coins(profit / times)));
            }
            lore.add(Format.shortNumber(Math.floor(traded)) + (orders ? " bought a day" : " sold a day")
                    + (seconds > 0 && daily * Math.max(SHORTEST, seconds) < 86_400 ? ", about " + daily + " for you" : ""));
            boolean said = false;
            for (var need : needs) {
                if (need.state() == AccessoryNeed.State.MET) continue;
                said = true;
                if (need.state() == AccessoryNeed.State.UNKNOWN) lore.add("Check " + need.text());
                else lore.add("Needs " + need.text() + (need.progress().isEmpty() ? "" : " · " + need.progress()));
            }
            if (locked && !said) lore.add("Not unlocked yet");
            return lore;
        }
    }

    /** One price and how many are for sale or wanted at it. */
    private record Level(double price, double amount) {}

    private final Prices prices;
    private final RecipeBookDetails details;
    private final boolean orders;
    private final SaleFees fees;
    private final ForgeTime time;
    private final Map<String, List<Level>> asks = new HashMap<>();

    private RecipeBookProfit(RecipeBookDetails details, boolean orders, ForgeTime time) {
        this.time = time;
        this.details = details;
        this.orders = orders;
        prices = details.prices();
        fees = SaleFees.of(details.values());
    }

    /** One row per item, the best first; what the player cannot make yet stands at the end. Empty without a market. */
    static Map<String, Row> list(List<String> keys, RecipeBookDetails details, RecipeKind kind, boolean orders) {
        return list(keys, details, kind, orders, ForgeTime.of(details.values()));
    }

    static Map<String, Row> list(List<String> keys, RecipeBookDetails details, RecipeKind kind, boolean orders, ForgeTime time) {
        if (details.prices().valuation() == Valuation.NPC) return Map.of();
        var search = new RecipeBookProfit(details, orders, time);
        var progress = details.values().get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE);
        var mountain = details.values().get(RecipeBookDetails.HOTM).stream().mapToLong(Long::longValue).findFirst();
        Set<String> shut = details.trackers() == null ? new HashSet<>()
                : CraftPlanBook.decode(details.trackers().tracker(CraftSteps.RECIPES)::label).locked();
        var rows = new ArrayList<Map.Entry<String, Row>>();
        for (String key : keys) {
            Row best = null;
            for (var recipe : details.recipes().producing(key)) {
                if (recipe.kind() != kind || recipe.inputs().isEmpty() || recipe.outputs().size() != 1) continue;
                var row = search.row(key, recipe, progress, mountain, shut.contains(key.toUpperCase(Locale.ROOT)));
                if (row != null && (best == null || order(row) > order(best))) best = row;
            }
            if (best != null) rows.add(Map.entry(key, best));
        }
        rows.sort(Comparator.comparing((Map.Entry<String, Row> e) -> e.getValue().locked())
                .thenComparingDouble(e -> -order(e.getValue())));
        var result = new LinkedHashMap<String, Row>();
        rows.forEach(e -> result.put(e.getKey(), e.getValue()));
        return result;
    }

    private static double order(Row row) { return row.seconds() > 0 ? row.hourly() : row.profit(); }

    private Row row(String key, Recipe recipe, PlayerProgress progress, OptionalLong mountain, boolean shut) {
        var book = prices.bazaarBook(key).orElse(null);
        if (book == null || book.buyOrders().isEmpty()) return null;
        var bids = bids(key, book);
        if (bids.isEmpty()) return null;
        long made = recipe.outputs().getFirst().count();
        double traded = (orders ? book.instantBuysWeek() : book.instantSellsWeek()) / 7.0;
        long limit = (long) (Math.min(traded * SHARE, ORDER) / made);
        var parts = RecipeSteps.parts(recipe);
        for (var part : parts.entrySet()) {
            limit = Math.min(limit, (long) (Math.min(asks(part.getKey()).stream().mapToDouble(Level::amount).sum(), ORDER) / part.getValue()));
            if (limit <= 0) return null;
        }
        if (limit <= 0) return null;
        boolean forge = recipe.kind() == RecipeKind.FORGE;
        // One run fills a slot for hours, so the Forge is judged by one. More of anything else gets dearer and sells for less:
        // the profit of the next craft only falls, so the last one that pays is found by halving.
        long low = 1;
        long high = forge ? 1 : limit;
        while (low < high) {
            long middle = low + (high - low) / 2;
            if (worth(recipe, parts, bids, made, middle + 1) > worth(recipe, parts, bids, made, middle)) low = middle + 1;
            else high = middle;
        }
        double cost = cost(recipe, parts, low);
        double profit = fees.afterBazaar(sum(bids, low * made)) - cost;
        if (!(cost > 0) || !(profit >= cost * MARGIN) || profit < LEAST) return null;
        long seconds = forge ? recipe.time().map(time::duration).map(Duration::toSeconds).orElse(0L) : 0;
        if (forge && seconds <= 0) return null;
        var needs = CraftNeeds.of(recipe, progress, mountain);
        return new Row(recipe, low, limit, profit, cost, traded, seconds, needs,
                shut || AccessoryNeed.worst(needs) == AccessoryNeed.State.MISSING, orders);
    }

    /** Profit beyond what every craft has to bring; minus infinity past the known orders. */
    private double worth(Recipe recipe, Map<String, Long> parts, List<Level> bids, long made, long times) {
        double left = fees.afterBazaar(sum(bids, times * made)) - cost(recipe, parts, times) * (1 + MARGIN);
        return Double.isNaN(left) ? Double.NEGATIVE_INFINITY : left;
    }

    private double cost(Recipe recipe, Map<String, Long> parts, long times) {
        double cost = (double) recipe.coins() * times;
        for (var part : parts.entrySet()) cost += sum(asks(part.getKey()), (double) part.getValue() * times);
        return cost;
    }

    /** What so many cost or bring, from the best price on. NaN when there are not so many. */
    private static double sum(List<Level> levels, double count) {
        double coins = 0;
        for (var level : levels) {
            double taken = Math.min(count, level.amount());
            coins += taken * level.price();
            count -= taken;
            if (count <= 0) return coins;
        }
        return Double.NaN;
    }

    private List<Level> bids(String key, BazaarBook book) {
        if (!orders) return book.buyOrders().stream().map(l -> new Level(l.pricePerUnit(), l.amount())).toList();
        var offer = offer(prices, key);
        return offer.isEmpty() || offer.getAsDouble() > book.buyOrders().getFirst().pricePerUnit() * GAP ? List.of()
                : List.of(new Level(offer.getAsDouble(), Double.MAX_VALUE));
    }

    /** What a sell offer brings before tax: just the best offer now, but no more than usual in the last days. */
    static OptionalDouble offer(Prices prices, String key) {
        var now = prices.bazaarBuy(key);
        if (now.isEmpty()) return now;
        double[] before = prices.bazaarHistory(key, DAYS).stream().mapToDouble(point -> point.buy())
                .filter(price -> price > 0).sorted().toArray();
        return before.length < SAMPLES ? now : OptionalDouble.of(Math.min(now.getAsDouble(), before[before.length / 2]));
    }

    /** Where the material comes from, cheapest first: the offers there are, or one's own order, and an NPC's daily stock. */
    private List<Level> asks(String key) {
        return asks.computeIfAbsent(key, id -> {
            var levels = new ArrayList<Level>();
            var book = prices.bazaarBook(id).orElse(null);
            if (book != null && orders && !book.buyOrders().isEmpty()) {
                // A lone low order far under the offers is a hope as well.
                double least = prices.bazaarBuy(id).orElse(0) / GAP;
                levels.add(new Level(Math.max(book.buyOrders().getFirst().pricePerUnit() + 0.1, least),
                        book.instantSellsWeek() / 7.0 * SHARE));
            } else if (book != null && !orders) {
                double day = book.instantBuysWeek() / 7.0 * SHARE;
                for (var level : book.sellOffers()) {
                    double amount = Math.min(day, level.amount());
                    if (amount <= 0) break;
                    levels.add(new Level(level.pricePerUnit(), amount));
                    day -= amount;
                }
            } else if (book == null) {
                // Bought at auction: only what several people sell, and at what it usually costs when that is more.
                prices.cleanBin(id).filter(bin -> bin.listings() >= LISTINGS).ifPresent(bin -> levels.add(new Level(
                        Math.max(bin.coins(), prices.averageBin(id, 1).orElse(0)), bin.listings() / 2)));
            }
            for (var shop : details.recipes().producing(id)) {
                if (shop.kind() != RecipeKind.NPC_SHOP || !shop.inputs().isEmpty() || shop.coins() <= 0
                        || shop.requirement().isPresent()) continue;
                levels.add(new Level((double) shop.coins() / shop.outputs().getFirst().count(), NpcStock.today(details.values())));
                break;
            }
            levels.sort(Comparator.comparingDouble(Level::price));
            return levels;
        });
    }
}
