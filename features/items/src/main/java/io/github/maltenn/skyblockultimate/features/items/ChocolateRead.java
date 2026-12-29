package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;
import java.util.function.Function;
import static io.github.maltenn.skyblockultimate.features.items.ChocolatePatterns.*;

final class ChocolateRead {
    private ChocolateRead() {}

    enum Kind { SHOP, OPTIONS, HOPPITY }
    record Factory(long balance, OptionalDouble perSecond) {}
    record Material(String name, Optional<String> id, long amount) {}
    record Entry(SkyblockItem item, OptionalLong chocolate, double coins, List<Material> materials,
                 boolean available, boolean readable) {
        String name() { return item.name(); }
        int count() { return Math.max(1, item.count()); }
    }

    static Optional<Kind> kind(String title, List<SkyblockItem> items) {
        if (TITLE.compiled().matcher(title).matches()) return Optional.of(Kind.SHOP);
        if (HOPPITY.compiled().matcher(title).matches()) return Optional.of(Kind.HOPPITY);
        if (OPTIONS.compiled().matcher(title).matches() && items.stream().flatMap(i -> i.lore().stream())
                .anyMatch(line -> BACK.compiled().matcher(line.strip()).matches())) return Optional.of(Kind.OPTIONS);
        return Optional.empty();
    }

    static long number(String text) {
        return Long.parseLong(text.replace(",", ""));
    }

    static Optional<Factory> factory(Menu menu) {
        if (!menu.type().equals("chocolate_factory")) return Optional.empty();
        for (var item : menu.items()) {
            var balance = BALANCE.compiled().matcher(item.name().strip());
            if (!balance.matches()) continue;
            var rate = item.lore().stream().map(s -> RATE.compiled().matcher(s.strip()))
                    .filter(m -> m.matches()).mapToDouble(m -> Double.parseDouble(m.group("rate").replace(",", "")))
                    .filter(Double::isFinite).findFirst();
            try {
                return Optional.of(new Factory(number(balance.group("amount")), rate));
            } catch (NumberFormatException overflow) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    static OptionalLong spent(List<SkyblockItem> items) {
        for (var item : items) for (var line : item.lore()) {
            var match = SPENT.compiled().matcher(line.strip());
            if (match.matches()) {
                try {
                    return OptionalLong.of(number(match.group("amount")));
                } catch (NumberFormatException overflow) {
                    return OptionalLong.empty();
                }
            }
        }
        return OptionalLong.empty();
    }

    private static boolean click(String line) {
        return NpcShopPatterns.CLICK.compiled().matcher(line.strip()).matches();
    }

    static List<String> block(List<String> lore) {
        for (int i = lore.size() - 1; i >= 0; i--) {
            if (!ItemMatches.matches(EssencePatterns.LABEL, lore.get(i).strip(), "Cost")) continue;
            int end = i + 1;
            while (end < lore.size() && !lore.get(end).isBlank() && !click(lore.get(end))) end++;
            return lore.subList(i + 1, end);
        }
        return List.of();
    }

    static boolean paysChocolate(SkyblockItem item) {
        return block(item.lore()).stream().anyMatch(s -> COST.compiled().matcher(s.strip()).matches());
    }

    static Optional<Entry> entry(SkyblockItem item, Function<String, Optional<String>> ids) {
        var lines = block(item.lore());
        if (lines.isEmpty()) return Optional.empty();
        var chocolate = OptionalLong.empty();
        double coins = 0;
        var materials = new ArrayList<Material>();
        boolean readable = true;
        for (String raw : lines) {
            String line = raw.strip();
            if (CookieBuff.BITS_COST.compiled().matcher(line).matches()) return Optional.empty();
            var cost = COST.compiled().matcher(line);
            var money = NpcShopPatterns.COST_COINS.compiled().matcher(line);
            try {
                if (cost.matches()) {
                    if (chocolate.isPresent()) readable = false;
                    chocolate = OptionalLong.of(number(cost.group("amount")));
                    if (chocolate.getAsLong() == 0) readable = false;
                } else if (money.matches()) {
                    coins += Double.parseDouble(money.group("coins").replace(",", ""));
                    if (!Double.isFinite(coins) || coins > Long.MAX_VALUE) readable = false;
                } else {
                    var extra = material(line, ids);
                    if (extra == null || extra.amount() <= 0) readable = false;
                    else materials.add(extra);
                }
            } catch (NumberFormatException overflow) {
                readable = false;
            }
        }
        return Optional.of(new Entry(item, chocolate, coins, List.copyOf(materials),
                item.lore().stream().anyMatch(ChocolateRead::click), readable));
    }

    private static Material material(String line, Function<String, Optional<String>> ids) {
        var essence = EssencePatterns.COST.compiled().matcher(line);
        if (essence.matches()) {
            String type = essence.group("type");
            return new Material(type + " Essence", Optional.of("ESSENCE_" + type.toUpperCase(Locale.ROOT)),
                    number(essence.group("amount")));
        }
        var currency = NpcShopPatterns.COST_CURRENCY.compiled().matcher(line);
        if (currency.matches()) {
            String name = currency.group("name");
            return new Material(name, ids.apply(name), number(currency.group("amount")));
        }
        var stack = NpcShopPatterns.COST_ITEM.compiled().matcher(line);
        if (!stack.matches() || stack.group("name").equals("???")) return null;
        String name = stack.group("name");
        String amount = stack.group("before") == null ? stack.group("after") : stack.group("before");
        return new Material(name, ids.apply(name), amount == null ? 1 : number(amount));
    }
}
