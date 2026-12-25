package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;

final class MuseumRanking {
    /**
     * The cheapest way to one piece.
     *
     * @param coins infinite when nobody can say
     * @param seller the NPC who sells it, or empty
     */
    record Way(double coins, String seller, boolean craft) {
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
        return row(entry, prices, crafts, null, owned, Set.of());
    }

    /** @param bound owned pieces of which one copy is soulbound: donating that one costs nothing */
    static Row row(MuseumChains.Entry entry, Prices prices, CraftCosts crafts, Recipes recipes, Set<String> owned,
                   Set<String> bound) {
        boolean market = prices.valuation() != Valuation.NPC;
        boolean holds = owned.containsAll(entry.pieces());
        double price = 0;
        double resale = 0;
        var lacking = new LinkedHashMap<String, Way>();
        for (String piece : entry.pieces()) {
            if (!owned.contains(piece)) {
                Way way = entry.bound() ? Way.UNKNOWN : way(piece, prices, crafts, recipes);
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
    private static Way way(String piece, Prices prices, CraftCosts crafts, Recipes recipes) {
        CraftQuote quote = crafts == null ? null : crafts.quote(piece).orElse(null);
        if (quote != null && quote.unitCost() > 0) {
            String seller = quote.route() == CraftQuote.Route.NPC_SHOP ? seller(quote, recipes) : "";
            return new Way(quote.unitCost(), seller, quote.route() == CraftQuote.Route.CRAFT);
        }
        double worth = prices.valuation() == Valuation.NPC ? 0 : prices.worthOf(piece).orElse(0);
        return worth > 0 ? new Way(worth, "", false) : Way.UNKNOWN;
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
