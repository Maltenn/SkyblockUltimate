package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The upgrades a type of item takes and this one lacks, cheapest first, those without a price and those only a
 * finished item is worth last. Which type takes what is what each upgrade's own description says.
 */
final class MissingUpgrades {
    private static final Set<String> WEAPONS = Set.of("SWORD", "LONGSWORD", "BOW");
    private static final Set<String> ARMOR = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
    private static final Set<String> ACCESSORIES = Set.of("ACCESSORY", "HATCESSORY");
    private static final Set<String> OTHERS = Set.of("GAUNTLET", "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET",
            "PICKAXE", "DRILL", "AXE", "SHOVEL", "FARMING TOOL", "FISHING ROD", "WAND", "VACUUM");
    private static final String STAR = " star";
    private static final String MORE_STARS = " more star";
    private static final int HOT_POTATO = 10;
    private static final int FUMING = 5;

    /** From here on a part is for an item that has the rest already (docs/game/guides/item-upgrades.md). */
    static final double DEAR = 20e6;
    private static final List<String> COMBAT = List.of("RUBY", "AMETHYST", "SAPPHIRE", "JASPER", "ONYX", "OPAL");
    private static final List<String> MINING = List.of("JADE", "AMBER", "TOPAZ");
    private static final Map<String, List<String>> GEMS = Map.of("COMBAT", COMBAT,
            "DEFENSIVE", List.of("RUBY", "AMETHYST", "OPAL"), "MINING", MINING,
            "UNIVERSAL", Stream.concat(COMBAT.stream(), MINING.stream()).toList());

    /**
     * FROM: several parts fit, the price is the cheapest one's. CHOICE: too different to price. LAST: only for an
     * item that has the rest. FEE: an NPC takes it, so it holds without a market too.
     */
    enum Kind { STEP, FROM, CHOICE, FEE, LAST }

    /**
     * @param coins what all of it costs today, empty when unknown or a matter of choice
     * @param parts what to buy and how many, empty when that is up to the player
     * @param how which way that price is, empty for the plain one
     */
    record Missing(String label, OptionalDouble coins, Kind kind, Map<String, Long> parts, String how) {
        Missing {
            parts = Map.copyOf(parts);
        }

        boolean last() {
            return kind == Kind.LAST;
        }

        Missing as(Kind other) {
            return new Missing(label, coins, other, parts, how);
        }

        /** The price in words, empty where a market price means nothing. */
        String price(boolean market) {
            if (kind == Kind.FEE) return Format.coins(coins.orElse(0)) + " a roll";
            if (kind == Kind.CHOICE) return "your choice";
            if (!market) return "";
            if (coins.isEmpty()) return "no price";
            return (kind == Kind.FROM ? "from " : "") + Format.coins(coins.getAsDouble());
        }

        /** What to do, with the way to the price only where there is a market. */
        String text(boolean market) {
            return label + (market && !how.isEmpty() ? " (" + how + ")" : "");
        }
    }

    /** A counted upgrade of {@code value_upgrades.tsv} for one type. */
    private record Extra(String type, String label, int full) {
    }

    private static final List<Extra> EXTRAS = List.of(new Extra("FARMING TOOL", "Farming for Dummies", 5),
            new Extra("VACUUM", "Farming for Dummies", 5), new Extra("VACUUM", "Bookworm", 5),
            new Extra("FISHING ROD", "Wet Book", 5), new Extra("DRILL", "Polarvoid", 5),
            new Extra("AXE", "Wood Singularity", 1), new Extra("WAND", "Mana Disintegrator", 10));

    private MissingUpgrades() {
    }

    /** The type without what the rarity line puts before it. VERIFIED live 2026-12-17: {@code EPIC SLAYER SWORD}. */
    static String plain(String type) {
        return type.startsWith("DUNGEON ") || type.startsWith("SLAYER ") ? type.substring(type.indexOf(' ') + 1) : type;
    }

    /** The plain type, empty for what takes no upgrades. */
    static String type(SkyblockItem item) {
        if (item.rarity().isEmpty() || item.pet().isPresent()) return "";
        String type = plain(item.type());
        return WEAPONS.contains(type) || ARMOR.contains(type) || ACCESSORIES.contains(type) || OTHERS.contains(type)
                ? type : "";
    }

    static List<Missing> of(SkyblockItem item, String type, Prices prices, ItemUpgrades upgrades) {
        return sorted(unsorted(item, type, prices, upgrades), prices);
    }

    static List<Missing> unsorted(SkyblockItem item, String type, Prices prices, ItemUpgrades upgrades) {
        boolean weapon = WEAPONS.contains(type);
        boolean armor = ARMOR.contains(type);
        List<Missing> out = new ArrayList<>();
        if (!item.recombobulated() && recombobulates(item, upgrades)) out.add(part("Recombobulator", 1, "RECOMBOBULATOR_3000", prices));
        // Only the line says so: accessories, wands and some gear take none.
        if (item.reforge().isEmpty() && item.lore().stream()
                .anyMatch(line -> ReforgePatterns.CAN_REFORGE.compiled().matcher(line.strip()).matches())) {
            out.add(new Missing("Reforge", OptionalDouble.of(ReforgeTable.ROLL_COST), Kind.FEE, Map.of(), ""));
        }
        if (weapon || armor) {
            int hot = HOT_POTATO - Math.min(HOT_POTATO, item.hotPotatoBooks());
            int fuming = FUMING - Math.clamp(item.hotPotatoBooks() - HOT_POTATO, 0, FUMING);
            if (hot > 0) out.add(part("Hot Potato Book", hot, "HOT_POTATO_BOOK", prices));
            if (fuming > 0) out.add(part("Fuming Potato Book", fuming, "FUMING_POTATO_BOOK", prices));
        }
        if (weapon && !item.artOfWar()) out.add(part("The Art of War", 1, "THE_ART_OF_WAR", prices).as(Kind.LAST));
        if (armor) {
            extra(item, new Extra(type, "Art of Peace", 1), prices, out);
            if (!out.isEmpty() && out.getLast().label().contains("Peace")) out.add(out.removeLast().as(Kind.LAST));
        }
        for (Extra extra : EXTRAS) {
            if (extra.type().equals(type)) extra(item, extra, prices, out);
        }
        int efficiency = item.enchantments().getOrDefault("efficiency", 0);
        if ((type.equals("PICKAXE") || type.equals("DRILL")) && efficiency >= 5 && efficiency < 10) {
            out.add(part("Silex", 10 - efficiency, prices.idForName("Silex").orElse("SIL_EX"), prices));
        }
        if (ACCESSORIES.contains(type) && item.attribute("talisman_enrichment").isEmpty()
                && item.rarity().filter(r -> r == Rarity.LEGENDARY || r == Rarity.MYTHIC).isPresent()) {
            out.add(new Missing("Enrichment", OptionalDouble.empty(), Kind.CHOICE, Map.of(), ""));
        }
        stars(item, prices, upgrades, out);
        gemSlots(item, prices, upgrades, out);
        return out;
    }

    /** Cheapest first, but nothing before what the game asks for first. */
    static List<Missing> sorted(List<Missing> steps, Prices prices) {
        boolean market = prices.valuation() == Valuation.MARKET;
        List<Missing> out = new ArrayList<>();
        for (Missing step : steps) out.add(market && step.coins().orElse(0) >= DEAR ? step.as(Kind.LAST) : step);
        out.sort(Comparator.comparing(Missing::last).thenComparing(step -> step.kind() == Kind.CHOICE)
                .thenComparingDouble(step -> step.coins().orElse(Double.MAX_VALUE)));
        after(out, "Hot Potato", "Fuming Potato");
        after(out, STAR, MORE_STARS);
        return out;
    }

    private static void after(List<Missing> steps, String first, String second) {
        int one = index(steps, first);
        int two = index(steps, second);
        // Never out of the group at the end into the steps before it, or the other way.
        if (one < 0 || two < 0 || two > one || steps.get(one).last() != steps.get(two).last()) return;
        steps.add(one, steps.remove(two));
    }

    private static int index(List<Missing> steps, String label) {
        for (int i = 0; i < steps.size(); i++) {
            String text = steps.get(i).label();
            if (text.contains(label) && (label.equals(MORE_STARS) || !text.contains(MORE_STARS))) return i;
        }
        return -1;
    }

    /** Hypixel's item list names those that never take one, such as the Book of Progression and the Voter's Badges. */
    private static boolean recombobulates(SkyblockItem item, ItemUpgrades upgrades) {
        var rarity = item.rarity().orElse(Rarity.COMMON);
        // Nothing stands above Very Special. An accessory is recombobulated for its Accessory Power, and one that is
        // Mythic already gains none: Special ones count for nothing (0.27.3).
        if (rarity == Rarity.VERY_SPECIAL || ACCESSORIES.contains(plain(item.type()))
                && AccessoryPower.recomb(rarity, item.id()) <= 0) return false;
        return upgrades == null || upgrades.facts(item.id()).flatMap(CatalogFacts::recombobulatable).orElse(true);
    }

    private static void extra(SkyblockItem item, Extra extra, Prices prices, List<Missing> out) {
        for (var row : UpgradeTable.load().rows()) {
            if (!row.label().equals(extra.label())) continue;
            Object value = row.value(item);
            int have = value == null ? 0 : UpgradeParts.number(value, row.read().equals("flag"));
            if (have < extra.full()) {
                out.add(part(row.item(), extra.full() - Math.max(0, have), prices.idForName(row.item()).orElse(""), prices));
            }
        }
    }

    /** What {@link #stars} calls them, for the Essence lines, which leave out what stands here already. */
    static boolean listsStars(SkyblockItem item, ItemUpgrades upgrades) {
        if (type(item).isEmpty() || unconverted(item, upgrades)) return false;
        int normal = upgrades.starCosts(item.id()).size();
        return item.stars() != normal || EssenceCosts.levels(item, upgrades).size() == normal;
    }

    /**
     * An ordinary item that Malik can make a dungeon item takes no stars before that. The item list names the price
     * of that step: the Catacombs level it gives some of them is missing on others (Arack, the Zombie Sword), and
     * the Axe of the Shredded has a level and takes stars as it is.
     */
    private static boolean unconverted(SkyblockItem item, ItemUpgrades upgrades) {
        return !item.isDungeonItem() && item.stars() == 0 && upgrades.dungeonConvertible(item.id());
    }

    private static void stars(SkyblockItem item, Prices prices, ItemUpgrades upgrades, List<Missing> out) {
        var levels = upgrades == null ? List.<List<UpgradeCost>>of() : EssenceCosts.levels(item, upgrades);
        int have = item.stars();
        if (levels.isEmpty()) {
            if (item.isDungeonItem() && have < 5 && !ACCESSORIES.contains(plain(item.type()))) {
                out.add(new Missing(count("star", 5 - have), OptionalDouble.empty(), Kind.STEP, Map.of(), ""));
            }
            return;
        }
        if (have >= levels.size() || unconverted(item, upgrades)) return;
        int normal = upgrades.starCosts(item.id()).size();
        if (have >= normal) {
            // Master stars only count in Master Mode, so they are missing only once the player began to add them.
            if (have > normal) out.add(stars("master star", have, levels.size(), levels, prices).as(Kind.LAST));
            return;
        }
        // The first three are cheap, the last two are not.
        int cheap = item.isDungeonItem() && normal == 5 && have < 3 ? 3 : have + 1;
        if (cheap < 5 && normal == 5 && have >= 3) cheap = 5;
        out.add(stars("star", have, cheap, levels, prices));
        if (cheap < normal) out.add(stars("more star", cheap, normal, levels, prices));
    }

    private static Missing stars(String what, int from, int to, List<List<UpgradeCost>> levels, Prices prices) {
        var costs = levels.subList(from, to);
        var totals = EssenceCosts.totals(costs);
        var only = totals.size() == 1 ? totals.entrySet().iterator().next() : null;
        String label = count(what, to - from);
        if (only != null && only.getKey().startsWith("ESSENCE_")) {
            label += ", " + Essence.number(only.getValue()) + " " + Essence.name(only.getKey().substring(8));
        }
        return new Missing(label, coins(costs, prices), Kind.STEP, only == null || only.getKey().equals(UpgradeCost.COINS) ? Map.of() : totals, "");
    }

    /** Slots that are open and empty, which take a gem of the player's choice, and slots still to be opened. */
    private static void gemSlots(SkyblockItem item, Prices prices, ItemUpgrades upgrades, List<Missing> out) {
        Set<String> open = new HashSet<>();
        item.unlockedGemSlots().forEach(slot -> open.add(slot.toUpperCase(Locale.ROOT)));
        List<List<UpgradeCost>> locked = new ArrayList<>();
        if (upgrades != null) {
            upgrades.gemSlotCosts(item.id()).forEach((slot, cost) -> {
                if (cost.isEmpty()) open.add(slot);
                else if (!open.contains(slot) && !item.gems().containsKey(slot)) locked.add(cost);
            });
        }
        open.removeAll(item.gems().keySet());
        if (!open.isEmpty()) out.add(gems(open, prices));
        if (!locked.isEmpty()) {
            out.add(new Missing(count("locked gem slot", locked.size()), coins(locked, prices), Kind.STEP, Map.of(), ""));
        }
    }

    /** Fine gems in those slots, the cheapest that fits. A slot of a kind nobody knows leaves all of it unpriced. */
    private static Missing gems(Set<String> slots, Prices prices) {
        Map<String, Long> parts = new HashMap<>();
        boolean choice = false;
        double coins = 0;
        for (String slot : slots) {
            int cut = slot.lastIndexOf('_');
            String kind = cut < 0 ? slot : slot.substring(0, cut);
            List<String> fit = GEMS.getOrDefault(kind, List.of(kind));
            choice |= fit.size() > 1;
            double best = Double.MAX_VALUE;
            for (String gem : fit) best = Math.min(best, PartPrice.of(fine(gem), prices).coins().orElse(Double.MAX_VALUE));
            coins = best == Double.MAX_VALUE ? Double.NaN : coins + best;
            if (fit.size() == 1) parts.merge(fine(kind), 1L, Long::sum);
        }
        return new Missing(count("empty gem slot", slots.size()),
                Double.isNaN(coins) ? OptionalDouble.empty() : OptionalDouble.of(coins), choice ? Kind.FROM : Kind.STEP,
                choice || Double.isNaN(coins) ? Map.of() : parts, "Fine");
    }

    private static String fine(String gem) {
        return "FINE_" + gem + "_GEM";
    }

    /** Empty as soon as one ingredient has no price: half a cost would sort it too low. */
    private static OptionalDouble coins(List<List<UpgradeCost>> costs, Prices prices) {
        double coins = 0;
        for (var entry : EssenceCosts.totals(costs).entrySet()) {
            var price = entry.getKey().equals(UpgradeCost.COINS) ? OptionalDouble.of(1)
                    : PartPrice.of(entry.getKey(), prices).coins();
            if (price.isEmpty()) return OptionalDouble.empty();
            coins += price.getAsDouble() * entry.getValue();
        }
        return costs.stream().anyMatch(List::isEmpty) ? OptionalDouble.empty() : OptionalDouble.of(coins);
    }

    private static Missing part(String label, int count, String id, Prices prices) {
        var price = PartPrice.of(id, prices).coins();
        return new Missing(count == 1 ? label : label.equals("Silex") || label.equals("Farming for Dummies")
                ? count + " " + label : count(label, count),
                price.isPresent() ? OptionalDouble.of(price.getAsDouble() * count) : price, Kind.STEP,
                id.isEmpty() ? Map.of() : Map.of(id, (long) count), "");
    }

    private static String count(String what, int count) {
        return count + " " + what + (count == 1 ? "" : "s");
    }
}
