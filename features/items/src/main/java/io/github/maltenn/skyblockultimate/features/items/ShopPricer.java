package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;
import java.util.function.Predicate;
import static io.github.maltenn.skyblockultimate.features.items.ShopTrade.*;

/** @param bound whether an item id can never be sold to players: a shop's own currency, even when an NPC pays a little for it */
record ShopPricer(Prices prices, String mode, long tax, double claim, Predicate<String> bound) {
    ShopPricer(Prices prices, String mode, long tax, double claim) {
        this(prices, mode, tax, claim, id -> false);
    }

    record Sale(double net, String source) {}
    /** @param bound the material is a currency players cannot sell to each other */
    record PerUnit(String name, double coins, OptionalDouble sells, boolean bound) {}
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
                    OptionalDouble.empty(), 1, true, false, "exact", 0, claim).net();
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
        Material single = null, unpriced = null, token = null;
        int tokens = 0;
        OptionalDouble unit = OptionalDouble.empty();
        for (Cost cost : trade.costs()) {
            switch (cost) {
                case Coins c -> coins += c.coins();
                case Material m -> {
                    count++;
                    single = m;
                    unit = m.key().map(this::unitNet).orElseGet(OptionalDouble::empty);
                    if (m.key().filter(bound).isPresent()) {
                        token = m;
                        tokens++;
                    }
                    if (unit.isEmpty()) {
                        missing.add(m.name());
                        unpriced = m;
                    }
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
        // What one unit of the only material earns; else of the soulbound currency, or of the only material
        // without a price, once the rest is paid.
        var per = Optional.<PerUnit>empty();
        if (trade.readable() && value.isPresent()) {
            if (count == 1) {
                per = Optional.of(new PerUnit(single.name(), (value.getAsDouble() - coins) / single.amount(), unit, tokens == 1));
            } else if (tokens == 1 && missing.stream().allMatch(token.name()::equals)) {
                double own = totals.getOrDefault(token, 0.0);
                per = Optional.of(new PerUnit(token.name(), (value.getAsDouble() - cost + own) / token.amount(),
                        own > 0 ? OptionalDouble.of(own / token.amount()) : OptionalDouble.empty(), true));
            } else if (missing.size() == 1) {
                per = Optional.of(new PerUnit(unpriced.name(), (value.getAsDouble() - cost) / unpriced.amount(),
                        OptionalDouble.empty(), false));
            }
        }
        return new ShopQuote(trade, value, sale.map(Sale::source).orElse(""), cost, profit,
                List.copyOf(missing), per, Map.copyOf(totals));
    }
}
