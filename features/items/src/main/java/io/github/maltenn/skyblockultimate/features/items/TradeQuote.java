package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.math.BigDecimal;
import java.util.*;

record TradeQuote(Side you, Side them, boolean partial) {
    // Use the price key as identity so different pets and books don't collapse to the same id.
    record Entry(int slot, String id, String icon, String name, long count, double value, boolean unknownExtra,
                 boolean upgraded, OptionalDouble average, SkyblockItem item) {
        boolean unpriced() { return value <= 0; }

        double deviation(Prices prices) {
            double typical = average.orElse(0);
            return typical > 0 ? (prices.lowestBin(id).orElse(typical) - typical) * 100 / typical : 0;
        }

        String label() {
            return name + (count > 1 ? " ×" + Format.shortNumber(count) : "");
        }
    }

    record Side(List<Entry> entries, long coins, double total, int unpriced, List<String> unpricedNames,
                int npcOnly, List<Entry> suspicious, List<Integer> coinSlots) {
        boolean empty() { return entries.isEmpty() && coins == 0; }

        // Price both offers with today's data, including upgrade prices and the current stars setting.
        Side reprice(Prices prices, ItemUpgrades upgrades) {
            var builder = new Builder();
            builder.coins = coins;
            builder.coinSlots.addAll(coinSlots);
            for (var entry : entries) builder.add(entry.slot(), entry.item(), prices, upgrades, Long.MAX_VALUE);
            return builder.build();
        }

        double amount() { return total + coins; }
        boolean uncertain() { return unpriced > 0 || entries.stream().anyMatch(Entry::unknownExtra); }
        String display() { return Format.coins(amount()) + (uncertain() ? "+" : ""); }
    }

    double net() { return them.amount() - you.amount(); }
    long unpriced() { return you.unpriced + them.unpriced; }

    OptionalDouble percent() {
        return you.amount() > 0 ? OptionalDouble.of(net() * 100 / you.amount()) : OptionalDouble.empty();
    }

    boolean bad(long minimum, long percent) {
        return net() < 0 && -net() >= Math.max(minimum, you.amount() * percent / 100);
    }

    static List<String> signature(Side side) {
        var keys = new ArrayList<String>();
        for (var e : side.entries) keys.add(e.id + "×" + e.count);
        Collections.sort(keys);
        keys.add(Long.toString(side.coins));
        return List.copyOf(keys);
    }

    static TradeQuote of(Menu menu, List<SkyblockItem> items, Prices prices, ItemUpgrades upgrades) {
        return of(menu, items, prices, upgrades, 30);
    }

    static TradeQuote of(Menu menu, List<SkyblockItem> items, Prices prices, ItemUpgrades upgrades, long threshold) {
        var slots = TradeSlots.assign(menu, items);
        var you = new Builder();
        var them = new Builder();
        boolean partial = slots.missing() || !slots.unplaced().isEmpty();
        for (var slot : menu.items()) {
            var grid = TradeSlots.side(slot.slot());
            if (grid == TradeSlots.Side.NONE) continue;
            var builder = grid == TradeSlots.Side.YOU ? you : them;
            var item = slots.placed().get(slot.slot());
            if (item != null) {
                builder.add(slot.slot(), item, prices, upgrades, threshold);
            } else if (slot.skyblockId().isEmpty()) {
                try {
                    long amount = coins(slot);
                    builder.coins = Math.addExact(builder.coins, amount);
                    if (amount > 0) builder.coinSlots.add(slot.slot());
                } catch (ArithmeticException | NumberFormatException invalidAmount) {
                    partial = true;
                }
            }
        }
        return new TradeQuote(you.build(), them.build(), partial);
    }

    private static long coins(MenuItem slot) {
        var name = TradePatterns.COINS.compiled().matcher(slot.name().strip());
        boolean named = name.matches();
        if (!named && slot.lore().stream().noneMatch(ItemPatterns.LUMP_SUM.compiled().asMatchPredicate())) return 0;
        for (String line : slot.lore()) {
            var exact = TradePatterns.EXACT.compiled().matcher(line.strip());
            if (exact.matches()) {
                return Long.parseLong(exact.group("amount").replace(",", ""));
            }
        }
        if (!named) return 0;
        int power = switch (name.group("unit").toLowerCase(Locale.ROOT)) {
            case "k" -> 3;
            case "m" -> 6;
            case "b" -> 9;
            default -> 0;
        };
        String amount = name.group("amount").replace(",", "") + Objects.toString(name.group("fraction"), "");
        return new BigDecimal(amount).movePointRight(power).longValueExact();
    }

    private static final class Builder {
        final List<Entry> entries = new ArrayList<>();
        final List<Entry> flags = new ArrayList<>();
        final List<String> unknown = new ArrayList<>();
        final List<Integer> coinSlots = new ArrayList<>();
        long coins;
        int npc;
        double total;

        void add(int slot, SkyblockItem item, Prices prices, ItemUpgrades upgrades, long threshold) {
            String key = prices.exactKey(item);
            long count = MenuValue.count(item);
            double value = ItemValue.estimate(item, prices, upgrades).orElse(0) * count;
            var entry = new Entry(slot, key, item.iconId(), item.name(), count, value, ItemValue.partial(item, prices, upgrades),
                    ItemEstimate.of(item, prices, upgrades).filter(ItemEstimate::upgraded).isPresent(),
                    prices.averageBin(key, 3), item);
            entries.add(entry);
            if (entry.unpriced()) unknown.add(item.name());
            else {
                total += value;
                if (prices.lowestBin(key).isEmpty() && prices.bazaarSell(key).isEmpty()
                        && prices.bazaarBuy(key).isEmpty() && prices.npcSell(item.id()).isPresent()) npc++;
            }
            if (Math.abs(entry.deviation(prices)) >= threshold) flags.add(entry);
        }

        Side build() {
            entries.sort(Comparator.comparingDouble(Entry::value).reversed());
            return new Side(List.copyOf(entries), coins, total, unknown.size(), List.copyOf(unknown), npc,
                    List.copyOf(flags), List.copyOf(coinSlots));
        }
    }
}
