package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import java.util.*;
import java.util.function.Function;
import static io.github.maltenn.skyblockultimate.features.items.NpcShopPatterns.*;

/** @param blocked the lore says the player cannot pay. Upgrade menus say so too, so only a priced item is a trade then */
record ShopTrade(SkyblockItem item, List<Cost> costs, boolean readable, boolean blocked) {
    sealed interface Cost {}
    record Coins(double coins) implements Cost {}
    record Material(String name, Optional<String> key, long amount) implements Cost {}

    ShopTrade {
        costs = List.copyOf(costs);
    }

    static Optional<ShopTrade> read(SkyblockItem item, Function<String, Optional<String>> idForName) {
        return read(item, item.lore(), idForName);
    }

    /** The costs alone, for an icon that carries no SkyBlock item. {@link #item} is null then. */
    static Optional<ShopTrade> costs(List<String> lore, Function<String, Optional<String>> idForName) {
        // Every icon of every menu comes here, and hardly any names a cost.
        boolean cost = false;
        for (int i = 0; i < lore.size() && !cost; i++) cost = lore.get(i).contains("Cost");
        if (!cost) return Optional.empty();
        return read(null, lore, idForName);
    }

    private static Optional<ShopTrade> read(SkyblockItem item, List<String> lore, Function<String, Optional<String>> idForName) {
        int start = -1;
        boolean click = false;
        boolean blocked = false;
        for (int i = 0; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (ItemMatches.matches(EssencePatterns.LABEL, line, "Cost")) start = i + 1;
            if (ItemMatches.matches(CLICK, line, "Click")) click = true;
            if (ItemMatches.matches(SHORT, line, "You can't")) blocked = true;
        }
        if (!click && !blocked || start < 0) return Optional.empty();

        var costs = new ArrayList<Cost>();
        boolean readable = true;
        for (int i = start; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (line.isEmpty() || ItemMatches.matches(CLICK, line, "Click")
                    || ItemMatches.matches(SHORT, line, "You can't")) break;
            if (CookieBuff.BITS_COST.compiled().matcher(line).matches()) return Optional.empty();
            try {
                Cost cost = costLine(line, idForName);
                if (cost == null || cost instanceof Material m && m.amount() <= 0) readable = false;
                else costs.add(cost);
            } catch (NumberFormatException overflow) {
                readable = false;
            }
        }
        return costs.isEmpty() && readable ? Optional.empty() : Optional.of(new ShopTrade(item, costs, readable, blocked));
    }

    private static Cost costLine(String line, Function<String, Optional<String>> idForName) {
        var coins = COST_COINS.compiled().matcher(line);
        if (coins.matches()) {
            double amount = Double.parseDouble(coins.group("coins").replace(",", ""));
            return Double.isFinite(amount) ? new Coins(amount) : null;
        }
        var essence = EssencePatterns.COST.compiled().matcher(line);
        if (essence.matches()) {
            String type = essence.group("type");
            return new Material(type + " Essence", Optional.of("ESSENCE_" + type.toUpperCase(Locale.ROOT)),
                    amount(essence.group("amount")));
        }
        var currency = COST_CURRENCY.compiled().matcher(line);
        if (currency.matches()) {
            String name = currency.group("name");
            return new Material(name, idForName.apply(name), amount(currency.group("amount")));
        }
        var item = COST_ITEM.compiled().matcher(line);
        if (!item.matches() || item.group("name").equals("???")) return null;
        String name = item.group("name");
        String count = item.group("after") != null ? item.group("after") : item.group("before");
        return new Material(name, idForName.apply(name), count == null ? 1 : amount(count));
    }

    private static long amount(String number) {
        return Long.parseLong(number.replace(",", ""));
    }
}
