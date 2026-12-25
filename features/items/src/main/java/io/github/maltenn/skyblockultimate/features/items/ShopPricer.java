package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.ShopTrade.*;

record ShopPricer(Prices prices, String mode, long tax) {
    record Sale(double net, String source) {}
    record PerUnit(String name, double coins, OptionalDouble sells) {}
    record ShopQuote(ShopTrade trade, OptionalDouble value, String source, double cost,
                     OptionalDouble profit, List<String> missing, Optional<PerUnit> perUnit,
                     Map<Material, Double> totals) {
        String label() {
            var item = trade.item();
            // Anita names a stack herself. VERIFIED (live recording 2026-12-14): "Prismapump x4", four in the slot.
            String name = item.name();
            String own = " x" + item.count();
            if (item.count() > 1 && name.endsWith(own)) name = name.substring(0, name.length() - own.length());
            return name + (item.count() > 1 ? " ×" + Format.shortNumber(item.count()) : "");
        }

        String signed() {
            double amount = profit.orElseThrow();
            return amount == 0 ? "~0" : (amount > 0 ? "+" : "") + Format.coins(amount);
        }
    }

    OptionalDouble unitNet(String key) {
        return sale(key).stream().mapToDouble(Sale::net).findFirst();
    }

    private Optional<Sale> sale(String key) {
        // Ironman, Stranded and Bingo cannot use the Bazaar or the auction house.
        if (prices.valuation() == Valuation.NPC) return npc(key);
        boolean offer = mode.equals("offer");
        var sell = prices.bazaarSell(key);
        var buy = prices.bazaarBuy(key);
        if (sell.isPresent() || buy.isPresent()) {
            var side = offer ? buy : sell;
            return side.isEmpty() || side.getAsDouble() <= 0 ? Optional.empty()
                    : Optional.of(new Sale(side.getAsDouble() * (1 - tax / 10000.0), "Bazaar, " + mode));
        }
        var bin = prices.lowestBin(key);
        var median = prices.averageBin(key, 1);
        if (bin.isPresent() || median.isPresent()) {
            boolean typical = median.isPresent() && (offer || median.getAsDouble() <= bin.orElse(Double.MAX_VALUE));
            double basis = (typical ? median : bin).orElseThrow();
            // Cancel ListingQuote's one-coin undercut to charge fees at this exact price.
            long net = ListingQuote.quote(OptionalDouble.of(Math.round(basis) + 1.0), OptionalDouble.empty(),
                    OptionalDouble.empty(), 1, true, false, "exact", 0).net();
            return net <= 0 ? Optional.empty() : Optional.of(new Sale(net, typical ? "AH, median" : "AH, BIN"));
        }
        return npc(key);
    }

    private Optional<Sale> npc(String key) {
        var npc = prices.npcSell(key);
        return npc.isEmpty() ? Optional.empty() : Optional.of(new Sale(npc.getAsDouble(), "NPC"));
    }

    ShopQuote quote(ShopTrade trade) {
        var item = trade.item();
        var sale = sale(prices.priceKey(item));
        var value = sale.stream().mapToDouble(s -> s.net() * Math.max(1, item.count())).findFirst();
        var missing = new ArrayList<String>();
        var totals = new HashMap<Material, Double>();
        double coins = 0;
        double materials = 0;
        int count = 0;
        Material single = null;
        OptionalDouble unit = OptionalDouble.empty();
        for (Cost cost : trade.costs()) {
            switch (cost) {
                case Coins c -> coins += c.coins();
                case Material m -> {
                    count++;
                    single = m;
                    unit = m.key().map(this::unitNet).orElseGet(OptionalDouble::empty);
                    if (unit.isEmpty()) missing.add(m.name());
                    else {
                        double total = unit.getAsDouble() * m.amount();
                        totals.put(m, total);
                        materials += total;
                    }
                }
            }
        }
        double cost = coins + materials;
        var profit = trade.readable() && value.isPresent() && missing.isEmpty()
                ? OptionalDouble.of(value.getAsDouble() - cost) : OptionalDouble.empty();
        var per = trade.readable() && count == 1 && value.isPresent()
                ? Optional.of(new PerUnit(single.name(), (value.getAsDouble() - coins) / single.amount(), unit))
                : Optional.<PerUnit>empty();
        return new ShopQuote(trade, value, sale.map(Sale::source).orElse(""), cost, profit,
                List.copyOf(missing), per, Map.copyOf(totals));
    }
}
