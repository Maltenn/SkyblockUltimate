package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;

final class MuseumRanking {
    /**
     * @param lacking the pieces the player does not have yet
     * @param resale what an owned one still sells for, 0 while nothing can be sold
     */
    record Row(MuseumChains.Entry entry, String name, double price, boolean owned, List<String> lacking, double resale) {
        Row(MuseumChains.Entry entry, String name, double price, boolean owned) {
            this(entry, name, price, owned, List.of(), 0);
        }

        String cost() {
            return entry.bound() ? "Soulbound" : Double.isFinite(price) ? Format.shortNumber(price) : "no price";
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
        return row(entry, prices, crafts, owned, Set.of());
    }

    /** @param bound owned pieces of which one copy is soulbound: donating that one costs nothing */
    static Row row(MuseumChains.Entry entry, Prices prices, CraftCosts crafts, Set<String> owned, Set<String> bound) {
        double price = 0;
        double resale = 0;
        for (String piece : entry.pieces()) {
            double cost = prices.worthOf(piece).orElse(0);
            if (prices.valuation() != Valuation.NPC && !bound.contains(piece)) resale += Math.max(0, cost);
            if (cost <= 0 && crafts != null && prices.valuation() != Valuation.NPC && !entry.bound()) {
                cost = crafts.quote(piece).map(CraftQuote::unitCost).orElse(0.0);
            }
            price += cost > 0 ? cost : Double.POSITIVE_INFINITY;
        }
        boolean holds = owned.containsAll(entry.pieces());
        return new Row(entry, name(entry, prices), entry.bound() ? Double.POSITIVE_INFINITY : price, holds,
                entry.pieces().stream().filter(piece -> !owned.contains(piece)).toList(),
                holds && !entry.bound() ? resale : 0);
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
