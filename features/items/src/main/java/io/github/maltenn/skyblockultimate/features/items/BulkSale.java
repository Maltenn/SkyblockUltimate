package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;

/** What "Sell Inventory Now" or "Sell Sacks Now" pays against sell offers and NPCs. */
final class BulkSale {
    private static final double HALF = 0.5;
    private static final long WEEKLY = 10;

    /** @param coins before tax */
    record Line(String name, long count, double coins) {}

    /**
     * The button's own list: the dearest products, then one sum.
     *
     * @param rest coins for "Other items" before tax, 0 without that line
     * @param earn what arrives after tax
     */
    record Reading(boolean sacks, List<Line> lines, double rest, double earn, int earnLine) {
        double gross() { return lines.stream().mapToDouble(Line::coins).sum() + rest; }

        /** The share the player keeps, from the button's own numbers. */
        double kept(double fallback) {
            double share = earn / gross();
            return share > 0.9 && share <= 1.001 ? Math.min(1, share) : fallback;
        }
    }

    /** One product, all three after tax. An offer or NPC price nobody has is 0. */
    record Row(String id, String name, double now, double offer, double npc) {
        double loss() { return Math.max(0, Math.max(offer, npc) - now); }
        /** Pays under half of what another way would. */
        boolean bad() { return now < HALF * Math.max(offer, npc); }
    }

    /** @param whole whether every product sold is among the rows */
    record Check(List<Row> rows, boolean whole) {
        double offerGain() { return rows.stream().mapToDouble(row -> Math.max(0, row.offer - row.now)).sum(); }
        double npcGain() { return rows.stream().mapToDouble(row -> Math.max(0, row.npc - row.now)).sum(); }
        List<Row> bad() {
            return rows.stream().filter(Row::bad).sorted(Comparator.comparingDouble(Row::loss).reversed()).toList();
        }
    }

    private BulkSale() {}

    static Optional<Reading> read(String name, List<String> lore) {
        var button = BulkSalePatterns.BUTTON.compiled().matcher(name.strip());
        if (!button.matches()) return Optional.empty();
        var lines = new ArrayList<Line>();
        double rest = 0;
        for (int i = 0; i < lore.size(); i++) {
            var line = BulkSalePatterns.LINE.compiled().matcher(lore.get(i));
            if (line.matches()) {
                double coins = number(line.group("coins"));
                if (BulkSalePatterns.REST.compiled().matcher(line.group("name")).matches()) rest = coins;
                else lines.add(new Line(BazaarNames.plain(line.group("name")), (long) number(line.group("count")), coins));
                continue;
            }
            var earn = BulkSalePatterns.EARN.compiled().matcher(lore.get(i).strip());
            if (earn.matches() && !lines.isEmpty()) {
                return Optional.of(new Reading(button.group("from").equals("Sacks"), List.copyOf(lines), rest,
                        number(earn.group("coins")), i));
            }
        }
        return Optional.empty(); // Still "Loading...", or nothing to sell.
    }

    /** @param stock what the inventory or the sacks hold by product id, to look behind "Other items" */
    static Check check(Reading reading, Map<String, Long> stock, Prices prices, double fallback) {
        double kept = reading.kept(fallback);
        var rows = new ArrayList<Row>();
        var named = new HashSet<String>();
        boolean whole = true;
        for (var line : reading.lines()) {
            var id = BazaarNames.id(line.name(), prices);
            // Keep the row: the player's own list goes by name.
            if (id.isEmpty()) whole = false;
            else named.add(id.get());
            rows.add(row(id.orElse(""), line.name(), line.count(), line.coins(), kept, prices));
        }
        if (reading.rest() <= 0) return new Check(List.copyOf(rows), whole);
        var others = new ArrayList<Row>();
        double sum = 0;
        for (var entry : stock.entrySet()) {
            var unit = prices.bazaarSell(entry.getKey());
            if (named.contains(entry.getKey()) || entry.getValue() <= 0 || unit.isEmpty()) continue;
            double coins = unit.getAsDouble() * entry.getValue();
            sum += coins;
            others.add(row(entry.getKey(), prices.nameForId(entry.getKey()).orElse(entry.getKey()), entry.getValue(),
                    coins, kept, prices));
        }
        // Products on the Instasell Ignore List, an old sack reading or a page that sells only its own products
        // would add things that are not sold. Trust our list only when it comes to the same sum.
        boolean same = whole && Math.abs(sum - reading.rest()) <= reading.rest() * 0.1;
        if (same) rows.addAll(others);
        return new Check(List.copyOf(rows), same);
    }

    private static Row row(String id, String name, long count, double coins, double kept, Prices prices) {
        double unit = prices.bazaarBuy(id).orElse(0);
        // Where fewer are bought in a week than are sold here, or hardly any, an offer's price is only a wish.
        boolean moves = prices.bazaarBook(id).map(book -> book.instantBuysWeek() >= Math.max(WEEKLY, count)).orElse(true);
        return new Row(id, name, coins * kept,
                moves ? unit * count * kept : 0, prices.npcSell(id).orElse(0) * count);
    }

    private static double number(String text) {
        return Double.parseDouble(text.replace(",", ""));
    }
}
