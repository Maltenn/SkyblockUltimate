package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EssenceCosts;
import io.github.maltenn.skyblockultimate.api.estimate.SocketedGem;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.items.FishingPlan.Step;
import io.github.maltenn.skyblockultimate.features.items.UpgradeWorth.Gain;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.TreeSet;

/** The audit's upgrades before its value threshold. Alternatives include the cost of every prerequisite. */
record FishingSteps(Prices prices, ItemUpgrades upgrades, OptionalLong mining) {
    List<List<Step>> choices(List<SkyblockItem> gear) {
        var groups = new ArrayList<List<Step>>();
        for (int i = 0; i < gear.size(); i++) {
            var item = gear.get(i);
            if (MissingUpgrades.type(item).isEmpty()) continue;
            var piece = new Piece(item, i + "/" + item.id() + "/", UpgradeWorth.fishing(item));
            if (MissingUpgrades.type(item).equals("FISHING ROD")) {
                var wet = new ArrayList<Step>();
                for (var step : MissingUpgrades.wetBooks(item, piece.worth, prices)) {
                    piece.add(wet, step.label(), "", step.gain().orElseThrow(), buy(step.parts()));
                }
                groups.add(wet);
                if (ToolParts.emptyLine(item)) {
                    var lines = new ArrayList<Step>();
                    for (var part : ToolParts.ALL) {
                        if (part.slot().equals("Line") && part.stats().containsKey(FishingPlan.SPEED)) {
                            piece.add(lines, part.name(), part.need(), piece.worth.stats(part.stats()),
                                    buy(Map.of(part.id(), 1L)));
                        }
                    }
                    groups.add(lines);
                }
                for (String book : List.of("angler", "piscary")) groups.add(piece.books(book));
            }
            groups.add(piece.stars());
            groups.add(piece.stones());
            piece.gems(groups);
        }
        groups.removeIf(List::isEmpty);
        return groups;
    }

    private boolean available(String id) {
        return !id.isEmpty() && prices.valuation() == Valuation.MARKET && (upgrades == null
                || upgrades.tradeable(id).orElse(true) && upgrades.soulbound(id).isEmpty());
    }

    private double buy(Map<String, Long> parts) {
        if (parts.isEmpty()) return Double.NaN;
        double total = 0;
        for (var part : parts.entrySet()) {
            String id = part.getKey();
            if (id.equals(UpgradeCost.COINS)) {
                total += part.getValue();
                continue;
            }
            if (!available(id)) return Double.NaN;
            double price = prices.bazaarBuy(id).orElseGet(() -> prices.lowestBin(id).orElse(Double.NaN));
            if (!(price > 0)) return Double.NaN;
            total += price * part.getValue();
        }
        return total;
    }

    private final class Piece {
        private final SkyblockItem item;
        private final String prefix;
        private final UpgradeWorth worth;

        Piece(SkyblockItem item, String prefix, UpgradeWorth worth) {
            this.item = item;
            this.prefix = prefix;
            this.worth = worth;
        }

        void add(List<Step> out, String label, String how, Gain gain, double cost) {
            add(out, label, how, gain, cost, false, null);
        }

        void add(List<Step> out, String label, String how, Gain gain, double cost, boolean raises, Gain raised) {
            long speed = FishingPlan.units(gain.stats().getOrDefault(FishingPlan.SPEED, 0.0));
            long chance = FishingPlan.units(gain.stats().getOrDefault(FishingPlan.CHANCE, 0.0));
            double price = prices.valuation() == Valuation.MARKET ? cost : Double.NaN;
            Step after = raised == null ? null : new Step(prefix + label, item, label, how,
                    FishingPlan.units(raised.stats().getOrDefault(FishingPlan.SPEED, 0.0)),
                    FishingPlan.units(raised.stats().getOrDefault(FishingPlan.CHANCE, 0.0)), price);
            if (speed > 0 || chance > 0 || after != null && after.speed() > 0 || raises && speed == 0 && chance == 0) {
                out.add(new Step(prefix + label, item, label, how, speed, chance, price, raises, after));
            }
        }

        List<Step> books(String id) {
            var book = EnchantBooks.load().find(id).orElseThrow();
            var out = new ArrayList<Step>();
            int start = item.enchantments().getOrDefault(id, 0);
            int level = start;
            double cost = 0;
            var route = new ArrayList<String>();
            while (level < EnchantSteps.top(book)) {
                if (level < book.table()) {
                    level = book.table();
                    route.add("Enchanting Table " + Format.roman(level));
                } else {
                    var next = EnchantSteps.next(book, level, prices);
                    level++;
                    var direct = EnchantSteps.direct(book, level, prices);
                    double whole = buy(direct.parts());
                    double via = next.label().equals(direct.label()) ? cost + buy(next.parts()) : Double.NaN;
                    if (Double.compare(whole, via) <= 0) {
                        route.clear();
                        route.add(direct.text(true));
                        cost = whole;
                    } else {
                        cost = via;
                        route.add(next.text(true));
                    }
                }
                add(out, book.name() + " " + Format.roman(level), String.join(" then ", route),
                        worth.book(id, start, level).orElseThrow(), cost);
            }
            return out;
        }

        List<Step> stars() {
            var out = new ArrayList<Step>();
            if (upgrades == null || MissingUpgrades.unconverted(item, upgrades)) return out;
            var levels = upgrades.starCosts(item.id());
            int have = item.stars();
            if (have < 0 || have >= levels.size()) return out;
            for (int to = have + 1; to <= levels.size(); to++) {
                var step = MissingUpgrades.rated(MissingUpgrades.stars("star", have, to, levels, prices),
                        to - have, item, worth, false);
                var costs = levels.subList(have, to);
                double price = costs.stream().anyMatch(List::isEmpty) ? Double.NaN : buy(EssenceCosts.totals(costs));
                add(out, step.label(), "Up to star " + to, step.gain().orElse(Gain.NONE), price);
            }
            return out;
        }

        List<Step> stones() {
            var out = new ArrayList<Step>();
            var old = ReforgeAdvice.current(item);
            var rarity = item.rarity().orElseThrow();
            if (item.reforge().isPresent() && old.flatMap(row -> ReforgeTable.stats(row, rarity)).isEmpty()) return out;
            boolean canRaise = !item.recombobulated() && MissingUpgrades.recombobulates(item, upgrades);
            double raise = buy(Map.of("RECOMBOBULATOR_3000", 1L));
            if (canRaise) worth.rarityUp(old).ifPresent(gain -> add(out, "Recombobulator", "Raises the rarity of this piece", gain, raise, true, null));
            for (var row : ReforgeTable.valid(item)) {
                if (row.stone().isEmpty() || old.filter(row::equals).isPresent() || ReforgeTable.stats(row, rarity).isEmpty()
                        || mining.orElse(Long.MAX_VALUE) < row.mining()) continue;
                var gain = worth.reforge(old, row, 0);
                String stone = row.stone().orElseThrow();
                String label = row.name() + " reforge";
                double cost = ReforgeAdvice.stoneId(row, prices).filter(FishingSteps.this::available).isPresent()
                        && ReforgeAdvice.price(row, prices).orElse(0) > 0
                        ? ReforgeAdvice.cost(row, rarity, prices).orElse(Double.NaN) : Double.NaN;
                add(out, label, stone, gain, cost);
                if (!canRaise) continue;
                // Apply the stone first, at today's rarity and fee. Only the new stone grows.
                worth.rarityUp(Optional.of(row)).ifPresent(extra -> {
                    var both = new HashMap<>(gain.stats());
                    extra.stats().forEach((key, amount) -> both.merge(key, amount, Double::sum));
                    add(out, label + " + Recombobulator", stone + " then Recombobulator", worth.stats(both), cost + raise, true, null);
                });
            }
            return out;
        }

        void gems(List<List<Step>> groups) {
            var costs = upgrades == null ? Map.<String, List<UpgradeCost>>of() : upgrades.gemSlotCosts(item.id());
            var slots = new TreeSet<>(item.unlockedGemSlots());
            slots.addAll(item.gems().keySet());
            slots.addAll(costs.keySet());
            for (String slot : slots) {
                if (!slot.startsWith("AQUAMARINE_")) continue;
                int index;
                try {
                    index = Integer.parseInt(slot.substring("AQUAMARINE_".length()));
                } catch (NumberFormatException damaged) {
                    continue;
                }
                if (index < 0 || index == Integer.MAX_VALUE) continue;
                var out = new ArrayList<Step>();
                String from = item.gems().getOrDefault(slot, "");
                boolean locked = from.isEmpty() && !item.unlockedGemSlots().contains(slot) && !costs.getOrDefault(slot, List.of()).isEmpty();
                double fee = locked ? buy(EssenceCosts.totals(List.of(costs.get(slot)))) : 0;
                var qualities = List.of("ROUGH", "FLAWED", "FINE", "FLAWLESS", "PERFECT");
                if (!from.isEmpty() && !qualities.contains(from)) continue;
                for (String quality : qualities) {
                    var gem = new SocketedGem(quality, "AQUAMARINE");
                    add(out, gem.name() + " #" + (index + 1), locked ? "Includes slot unlock" : "",
                            worth.gem(gem.type(), from, quality), fee + buy(Map.of(gem.id(), 1L)), false,
                            worth.gem(gem.type(), from, quality, true));
                }
                groups.add(out);
            }
        }
    }
}
