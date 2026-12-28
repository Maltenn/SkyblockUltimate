package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;

import io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitReader.Chest;
import io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitReader.Drop;

final class ChestProfitLedger {
    private ChestProfitLedger() {}

    private static final Map<String, String> FALLBACK = Map.ofEntries(
            Map.entry("Adaptive Blade", "STONE_BLADE"),
            Map.entry("Spirit Shortbow", "ITEM_SPIRIT_BOW"),
            Map.entry("Spirit Boots", "THORNS_BOOTS"),
            Map.entry("Spirit Stone", "SPIRIT_DECOY"),
            Map.entry("Warped Stone", "AOTE_STONE"),
            Map.entry("Necromancer's Brooch", "NECROMANCER_BROOCH"),
            Map.entry("Sadan's Brooch", "SADAN_BROOCH"),
            Map.entry("Giant's Sword", "GIANTS_SWORD"),
            Map.entry("Necron's Handle", "NECRON_HANDLE"),
            Map.entry("Wither Cloak Sword", "WITHER_CLOAK"),
            Map.entry("Necron Dye", "DYE_NECRON"),
            Map.entry("Livid Dye", "DYE_LIVID"),
            Map.entry("Shadow Warp", "SHADOW_WARP_SCROLL"),
            Map.entry("Wither Shield", "WITHER_SHIELD_SCROLL"),
            Map.entry("Implosion", "IMPLOSION_SCROLL"),
            Map.entry("Master Skull - Tier 3", "MASTER_SKULL_TIER_3"),
            Map.entry("Dungeon Disc", "DUNGEON_DISC_1"),
            Map.entry("Clown Disc", "DUNGEON_DISC_2"),
            Map.entry("Watcher Disc", "DUNGEON_DISC_3"),
            Map.entry("Old Disc", "DUNGEON_DISC_4"),
            Map.entry("Necron Disc", "DUNGEON_DISC_5"));
    private static final Set<String> UNSOLD = Set.of("DUNGEON_DISC_1", "DUNGEON_DISC_2", "DUNGEON_DISC_3",
            "DUNGEON_DISC_4", "DUNGEON_DISC_5", "MAXOR_THE_FISH", "STORM_THE_FISH", "GOLDOR_THE_FISH",
            "ULTIMATE_NO_PAIN_NO_GAIN", "ULTIMATE_COMBO", "ULTIMATE_BANK", "ULTIMATE_JERRY");

    record Options(boolean essence, boolean buy, boolean steady, boolean kismet, boolean advice, long margin) {
        static final Options DEFAULT = new Options(true, false, true, true, true, 0);
    }

    interface Market {
        // Negative means no quote. A real zero quote is distinct.
        double price(String id);
        /** What so many bring after the fees of the sale. Costs never go through here. */
        default double sale(String id, int count) { return price(id) * count; }
        /** What one costs to get: a key or a feather is bought, never sold. */
        default double cost(String id) { return price(id); }
        default String resolve(String name) { return null; }
        default String stackKey(Drop drop) { return drop.stack().id(); }
    }

    /** What the price setting means now: NPC prices for a profile that cannot trade, unless a source was chosen. */
    static boolean npc(Prices prices, String source) {
        return source.equals("auto") && prices.valuation() == Valuation.NPC;
    }

    static Market market(Prices prices, Options options) {
        return market(prices, options, false, SaleFees.NONE);
    }

    static Market market(Prices prices, Options options, boolean npc, SaleFees fees) {
        return new Market() {
            public String resolve(String name) { return prices.idForName(name).orElse(null); }
            public String stackKey(Drop drop) { return prices.priceKey(drop.stack()); }
            public double sale(String id, int count) {
                double coins = price(id) * count;
                if (npc) return coins;
                boolean bazaar = (options.buy ? prices.bazaarBuy(id) : prices.bazaarSell(id)).isPresent();
                if (bazaar) return fees.afterBazaar(coins);
                return prices.lowestBin(id).isPresent() ? fees.afterBin(coins) : coins;
            }
            public double cost(String id) {
                var ask = npc ? OptionalDouble.empty() : prices.bazaarBuy(id);
                return ask.isPresent() ? ask.getAsDouble() : price(id);
            }
            public double price(String id) {
                if (npc) {
                    // Nobody on such a profile buys a key or a feather, so using one costs no coins.
                    if (id.equals("DUNGEON_CHEST_KEY") || id.equals("KISMET_FEATHER")) return 0;
                    double coins = prices.npcSell(id).orElse(0);
                    return coins > 0 ? coins : -1;
                }
                var bazaar = options.buy ? prices.bazaarBuy(id) : prices.bazaarSell(id);
                if (bazaar.isPresent()) return bazaar.getAsDouble();
                var bin = prices.lowestBin(id);
                if (bin.isEmpty()) return prices.npcSell(id).orElse(-1);
                double value = bin.getAsDouble();
                return options.steady ? Math.min(value, prices.averageBin(id, 3).orElse(value)) : value;
            }
        };
    }

    enum Status { PRICED, MINIMUM, UNKNOWN, IGNORED, NO_MARKET }
    record Line(String name, double value, Status status) {}
    record Result(Chest chest, List<Line> lines, double key, double feather, double cost,
                  long profit, boolean complete) {
        String tier() { return chest.tier(); }
        boolean knownCost() { return cost >= 0; }
    }
    record Ranking(List<Result> rows, Result best, Result second, double featherPrice) {
        boolean hint(Result current, long threshold, boolean topTier) {
            return topTier && threshold > 0 && current.complete && !current.chest.rerolled()
                    && !current.chest.opened() && current.profit < threshold;
        }
    }

    /** Whether a reroll would throw away a good chest: worth this much, or with something on the player's list. */
    static boolean keep(Result open, long threshold, boolean favorite) {
        return !open.chest.rerolled() && !open.chest.opened()
                && (favorite || threshold > 0 && open.knownCost() && open.profit >= threshold);
    }

    static Ranking rank(Collection<Chest> chests, Market market, Options options) {
        return rank(chests, market, options, chests.stream().anyMatch(Chest::opened));
    }

    /** @param claimed whether the run's first chest is gone, so that every other one takes a key */
    static Ranking rank(Collection<Chest> chests, Market market, Options options, boolean claimed) {
        double key = market.cost("DUNGEON_CHEST_KEY");
        double feather = market.cost("KISMET_FEATHER");
        var rows = chests.stream().map(chest -> {
            var lines = chest.drops().stream().map(drop -> price(drop, market, options.essence)).toList();
            double keyCost = !chest.opened() && (claimed || chest.key()) ? key : 0;
            double used = options.kismet && chest.rerolled() ? feather : 0;
            double cost = chest.coins() < 0 || keyCost < 0 || used < 0 ? -1 : chest.coins() + keyCost + used;
            boolean complete = cost >= 0 && !lines.isEmpty() && lines.stream().noneMatch(l -> l.status == Status.UNKNOWN);
            long profit = Math.round(lines.stream().mapToDouble(Line::value).sum() - cost);
            return new Result(chest, lines, keyCost, used, cost, cost < 0 ? 0 : profit, complete);
        }).sorted(Comparator.comparing((Result r) -> r.chest.opened())
                .thenComparing(Result::complete, Comparator.reverseOrder())
                .thenComparing(Comparator.comparingLong(Result::profit).reversed())
                .thenComparingDouble(Result::cost)).toList();
        var eligible = rows.stream().filter(r -> r.complete && !r.chest.opened()).toList();
        Result best = eligible.isEmpty() || eligible.getFirst().profit <= 0 ? null : eligible.getFirst();
        Result second = null;
        // Once the first chest is gone, the best remaining choice already includes the key.
        boolean buyingSecond = claimed || (best != null && best.chest.key());
        if (best != null && buyingSecond && options.advice && best.profit >= options.margin) {
            second = best;
        } else if (best != null && !buyingSecond && options.advice && key >= 0 && eligible.size() > 1) {
            var next = eligible.get(1);
            if (next.profit - (next.chest.key() ? 0 : key) >= options.margin) second = next;
        }
        return new Ranking(rows, best, second, feather);
    }

    private static String key(String name) {
        return name.toUpperCase(Locale.ROOT).replace(' ', '_');
    }

    static Line price(Drop drop, Market market, boolean essenceEnabled) {
        String name = drop.name();
        var book = ChestProfitPatterns.BOOK.compiled().matcher(name);
        var essence = CroesusLore.ESSENCE.compiled().matcher(name);
        var shard = ChestProfitPatterns.SHARD.compiled().matcher(name);
        Line unknown = new Line(drop.label(), 0, Status.UNKNOWN);
        if (!essenceEnabled && essence.matches()) return new Line(drop.label(), 0, Status.IGNORED);
        if (drop.count() < 1 || drop.count() > 2304) return unknown;
        String id;
        if (drop.stack() != null) id = market.stackKey(drop);
        else if (book.matches()) {
            int level = Roman.parse(book.group("level")).orElse(0);
            if (level == 0) return unknown;
            id = ProductNames.book(book.group("name"), level);
        } else if (essence.matches()) id = "ESSENCE_" + key(essence.group(1));
        else if (shard.matches()) id = ProductNames.shard(shard.group("name"));
        else if (ChestProfitReader.matches(ChestProfitPatterns.PET, name)) {
            String cheap = market.price("SPIRIT;3") <= market.price("SPIRIT;4") ? "SPIRIT;3" : "SPIRIT;4";
            return market.price(cheap) < 0 ? unknown
                    : new Line(drop.label(), market.sale(cheap, drop.count()), Status.MINIMUM);
        } else {
            id = market.resolve(name);
            if (id == null) id = FALLBACK.get(name);
        }
        if (id == null) return unknown;
        double unit = market.price(id);
        if (unit >= 0) return new Line(drop.label(), market.sale(id, drop.count()), Status.PRICED);
        return unsold(id) ? new Line(drop.label(), 0, Status.NO_MARKET) : unknown;
    }

    private static boolean unsold(String id) {
        if (!id.startsWith("ENCHANTMENT_")) return UNSOLD.contains(id);
        int split = id.lastIndexOf('_');
        if (split < "ENCHANTMENT_".length()) return false;
        String name = id.substring("ENCHANTMENT_".length(), split);
        if (UNSOLD.contains(name)) return true;
        if (!name.equals("INFINITE_QUIVER") && !name.equals("FEATHER_FALLING")) return false;
        try {
            return Integer.parseInt(id.substring(split + 1)) >= 6;
        } catch (NumberFormatException invalid) {
            return false;
        }
    }
}
