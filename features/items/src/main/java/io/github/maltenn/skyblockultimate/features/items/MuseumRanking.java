package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;

final class MuseumRanking {
    /**
     * The cheapest way to one piece.
     *
     * @param coins infinite when nobody can say
     * @param seller the NPC who sells it, or empty
     */
    record Way(double coins, String seller, boolean craft, String check, String blocked) {
        Way(double coins, String seller, boolean craft) {
            this(coins, seller, craft, "", "");
        }

        static Way locked(CraftAccess access, String key) {
            String need = access.missing(key);
            return new Way(Double.POSITIVE_INFINITY, "", false, "", need.isEmpty() ? "Recipe locked" : need);
        }

        String hint() {
            return blocked.equals("Recipe locked") ? blocked
                    : (needsRecipe() ? "Needs " : "Cheaper once unlocked: ") + blocked;
        }

        boolean needsRecipe() { return !Double.isFinite(coins) && !blocked.isEmpty(); }
        static final Way UNKNOWN = new Way(Double.POSITIVE_INFINITY, "", false);

        boolean market() { return seller.isEmpty() && !craft; }
    }

    /**
     * @param price what is still to pay for the pieces that are lacking, or what giving an owned entry away costs
     * @param lacking the pieces the player does not have yet and how to get them
     * @param resale what an owned one still sells for, 0 while nothing can be sold
     */
    record Row(MuseumChains.Entry entry, String name, double price, boolean owned, Map<String, Way> lacking, double resale) {
        Row(MuseumChains.Entry entry, String name, double price, boolean owned) {
            this(entry, name, price, owned, Map.of(), 0);
        }

        String cost() {
            return entry.bound() ? "Soulbound" : Double.isFinite(price) && price > 0 ? Format.shortNumber(price) : "";
        }
        String xp() { return "+" + entry.xp() + " XP"; }
        /** Giving it away costs as much as buying it would. */
        boolean dear(long limit) { return limit > 0 && resale >= limit; }
        double rate() { return entry.xp() > 0 ? price / entry.xp() : Double.POSITIVE_INFINITY; }
    }

    static String name(MuseumChains.Entry entry, Prices prices) {
        return entry.pieces().contains(entry.id()) ? prices.nameForId(entry.id()).orElse(entry.id())
                : entry.id().replace('_', ' ');
    }

    static Row row(MuseumChains.Entry entry, Prices prices, CraftCosts crafts, Set<String> owned) {
        return new MuseumRanking(prices, crafts, null, new CraftAccess(PlayerProgress.NONE)).row(entry, owned, Set.of());
    }

    private final Prices prices;
    private final CraftCosts crafts;
    private final Recipes recipes;
    private final CraftAccess access;
    private final Map<String, Way> ways = new HashMap<>();

    MuseumRanking(Prices prices, CraftCosts crafts, Recipes recipes, CraftAccess access) {
        this.prices = prices;
        this.crafts = crafts;
        this.recipes = recipes;
        this.access = access;
    }

    /** @param bound owned pieces of which one copy is soulbound: donating that one costs nothing */
    Row row(MuseumChains.Entry entry, Set<String> owned, Set<String> bound) {
        boolean market = prices.valuation() != Valuation.NPC;
        boolean holds = owned.containsAll(entry.pieces());
        double price = 0;
        double resale = 0;
        var lacking = new LinkedHashMap<String, Way>();
        for (String piece : entry.pieces()) {
            if (!owned.contains(piece)) {
                Way way = entry.bound() ? Way.UNKNOWN : ways.computeIfAbsent(piece, this::way);
                lacking.put(piece, way);
                price += way.coins();
            } else if (holds && market && !bound.contains(piece)) {
                double worth = prices.worthOf(piece).orElse(0);
                resale += Math.max(0, worth);
                price += worth > 0 ? worth : Double.POSITIVE_INFINITY;
            }
        }
        return new Row(entry, name(entry, prices), entry.bound() ? Double.POSITIVE_INFINITY : price, holds,
                Collections.unmodifiableMap(lacking), entry.bound() ? 0 : resale);
    }

    /** What an NPC pays for an item is never what it costs: without a market only a shop or a recipe has a price. */
    private Way way(String piece) {
        CraftQuote quote = crafts == null ? null : crafts.quote(piece).orElse(null);
        if (quote != null && quote.unitCost() > 0) {
            return best(quote, new HashSet<>());
        }
        // On a profile without a market, even the ingredients often have no quote.
        if (prices.valuation() == Valuation.NPC && recipes != null && access.locked(piece)
                && recipes.producing(piece).stream().anyMatch(r -> r.kind() == RecipeKind.CRAFTING)) {
            return Way.locked(access, piece);
        }
        double worth = prices.valuation() == Valuation.NPC ? 0 : prices.worthOf(piece).orElse(0);
        return worth > 0 ? new Way(worth, "", false) : Way.UNKNOWN;
    }

    /** Parts are per output. Replace only their contribution, keeping any fee and fractional yield. */
    private Way best(CraftQuote quote, Set<String> path) {
        String key = quote.key();
        if (path.size() >= 12 || !path.add(key)) return Way.UNKNOWN;
        try {
            Way way = price(quote, path);
            if (way.blocked.isEmpty() && Double.isFinite(way.coins)) return way;

            // A direct shop can itself take crafted ingredients. Check those too.
            var direct = crafts.direct(key).orElse(null);
            if (direct != null && !direct.equals(quote)) {
                Way buy = price(direct, path);
                if (buy.coins < way.coins) way = new Way(buy.coins, buy.seller, false, buy.check, way.blocked);
            }
            if (prices.valuation() != Valuation.NPC && (direct == null || direct.route() == CraftQuote.Route.NPC_SHOP)) {
                double market = prices.purchaseBin(key).orElse(0);
                double bazaar = prices.bazaarBuy(key).orElse(0);
                if (bazaar > 0 && (market <= 0 || bazaar < market)) market = bazaar;
                if (market > 0 && market < way.coins) way = new Way(market, "", false, "", way.blocked);
            }
            return way;
        } finally {
            path.remove(key);
        }
    }

    private Way price(CraftQuote quote, Set<String> path) {
        boolean craft = quote.route() == CraftQuote.Route.CRAFT;
        String key = quote.key();
        if (craft && access.locked(key)) return Way.locked(access, key);
        String check = craft ? access.check(key) : "";
        String blocked = "";
        double coins = quote.unitCost();
        for (var part : quote.parts()) {
            if (part.route() != CraftQuote.Route.CRAFT && part.route() != CraftQuote.Route.NPC_SHOP) continue;
            var child = crafts.quote(part.key()).orElse(null);
            Way next = child == null ? Way.UNKNOWN : best(child, path);
            if (check.isEmpty()) check = next.check;
            if (blocked.isEmpty()) blocked = next.blocked;
            if (!Double.isFinite(next.coins)) return new Way(Double.POSITIVE_INFINITY, "", false, "", blocked);
            coins += (next.coins - part.unitCost()) * part.count();
        }
        String seller = quote.route() == CraftQuote.Route.NPC_SHOP ? seller(quote, recipes) : "";
        return new Way(coins, seller, craft, check, blocked);
    }

    private static String seller(CraftQuote quote, Recipes recipes) {
        if (recipes != null && quote.recipeId().isPresent()) {
            for (Recipe recipe : recipes.producing(quote.key())) {
                if (!recipe.id().equals(quote.recipeId().get())) continue;
                String where = recipe.where().orElse("NPC shop");
                int note = where.indexOf(" (");
                return note > 0 ? where.substring(0, note) : where;
            }
        }
        return "NPC shop";
    }

    /** @param limit owned entries that would sell for this much lose their head start, 0 for none */
    static Comparator<Row> order(String sort, boolean first, long limit) {
        Comparator<Row> by = switch (sort) {
            case "cheapest" -> Comparator.comparingDouble(Row::price);
            case "xp" -> Comparator.comparingInt((Row row) -> row.entry.xp()).reversed();
            default -> Comparator.comparingDouble(Row::rate);
        };
        return Comparator.comparing((Row row) -> first && !(row.owned && !row.dear(limit)))
                .thenComparing(row -> row.entry.bound()).thenComparing(by)
                .thenComparingDouble(Row::price).thenComparing(Row::name);
    }
}
