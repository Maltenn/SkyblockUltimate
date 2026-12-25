package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;

final class MuseumRanking {
    record Row(MuseumChains.Entry entry, String name, double price, boolean owned, List<String> lacking) {
        String cost() {
            return entry.bound() ? "Soulbound" : Double.isFinite(price) ? Format.shortNumber(price) : "no price";
        }
        String xp() { return "+" + entry.xp() + " XP"; }
        double rate() { return entry.xp() > 0 ? price / entry.xp() : Double.POSITIVE_INFINITY; }
    }

    static String name(MuseumChains.Entry entry, Prices prices) {
        return entry.pieces().contains(entry.id()) ? prices.nameForId(entry.id()).orElse(entry.id())
                : entry.id().replace('_', ' ');
    }

    static Row row(MuseumChains.Entry entry, Prices prices, CraftCosts crafts, Set<String> owned) {
        double price = 0;
        for (String piece : entry.pieces()) {
            double cost = prices.worthOf(piece).orElse(0);
            if (cost <= 0 && crafts != null && prices.valuation() != Valuation.NPC && !entry.bound()) {
                cost = crafts.quote(piece).map(CraftQuote::unitCost).orElse(0.0);
            }
            price += cost > 0 ? cost : Double.POSITIVE_INFINITY;
        }
        return new Row(entry, name(entry, prices), entry.bound() ? Double.POSITIVE_INFINITY : price,
                owned.containsAll(entry.pieces()),
                entry.pieces().stream().filter(piece -> !owned.contains(piece)).toList());
    }

    static Comparator<Row> order(String sort, boolean first) {
        Comparator<Row> by = switch (sort) {
            case "cheapest" -> Comparator.comparingDouble(Row::price);
            case "xp" -> Comparator.comparingInt((Row row) -> row.entry.xp()).reversed();
            default -> Comparator.comparingDouble(Row::rate);
        };
        return Comparator.comparing((Row row) -> first && !row.owned)
                .thenComparing(row -> row.entry.bound()).thenComparing(by)
                .thenComparingDouble(Row::price).thenComparing(Row::name);
    }
}
