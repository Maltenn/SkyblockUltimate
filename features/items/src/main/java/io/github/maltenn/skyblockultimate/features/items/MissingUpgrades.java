package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * The upgrades a type of item takes and this one lacks, cheapest first, those without a price last. Which
 * type takes what is what each upgrade's own description says.
 */
final class MissingUpgrades {
    private static final Set<String> WEAPONS = Set.of("SWORD", "LONGSWORD", "BOW");
    private static final Set<String> ARMOR = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
    private static final Set<String> ACCESSORIES = Set.of("ACCESSORY", "HATCESSORY");
    private static final Set<String> OTHERS = Set.of("GAUNTLET", "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET",
            "PICKAXE", "DRILL", "AXE", "SHOVEL", "FARMING TOOL", "FISHING ROD", "WAND", "VACUUM");
    private static final int HOT_POTATO = 10;
    private static final int FUMING = 5;

    /** @param coins what all of it costs today, empty when unknown or a matter of choice */
    record Missing(String label, OptionalDouble coins) {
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
        boolean weapon = WEAPONS.contains(type);
        boolean armor = ARMOR.contains(type);
        List<Missing> out = new ArrayList<>();
        if (!item.recombobulated() && recombobulates(item, upgrades)) out.add(part("Recombobulator", 1, "RECOMBOBULATOR_3000", prices));
        // Only the line says so: accessories, wands and some gear take none.
        if (item.reforge().isEmpty() && item.lore().stream()
                .anyMatch(line -> ReforgePatterns.CAN_REFORGE.compiled().matcher(line.strip()).matches())) {
            out.add(new Missing("Reforge", OptionalDouble.empty()));
        }
        if (weapon || armor) {
            int hot = HOT_POTATO - Math.min(HOT_POTATO, item.hotPotatoBooks());
            int fuming = FUMING - Math.clamp(item.hotPotatoBooks() - HOT_POTATO, 0, FUMING);
            if (hot > 0) out.add(part("Hot Potato Book", hot, "HOT_POTATO_BOOK", prices));
            if (fuming > 0) out.add(part("Fuming Potato Book", fuming, "FUMING_POTATO_BOOK", prices));
        }
        if (weapon && !item.artOfWar()) out.add(part("The Art of War", 1, "THE_ART_OF_WAR", prices));
        if (armor) extra(item, new Extra(type, "Art of Peace", 1), prices, out);
        for (Extra extra : EXTRAS) {
            if (extra.type().equals(type)) extra(item, extra, prices, out);
        }
        int efficiency = item.enchantments().getOrDefault("efficiency", 0);
        if ((type.equals("PICKAXE") || type.equals("DRILL")) && efficiency >= 5 && efficiency < 10) {
            out.add(part("Silex", 10 - efficiency, prices.idForName("Silex").orElse("SIL_EX"), prices));
        }
        if (ACCESSORIES.contains(type) && item.attribute("talisman_enrichment").isEmpty()
                && item.rarity().filter(r -> r == Rarity.LEGENDARY || r == Rarity.MYTHIC).isPresent()) {
            out.add(new Missing("Enrichment", OptionalDouble.empty()));
        }
        stars(item, prices, upgrades, out);
        gemSlots(item, prices, upgrades, out);
        out.sort(Comparator.comparingDouble(part -> part.coins().orElse(Double.MAX_VALUE)));
        return out;
    }

    /** Hypixel's item list names those that never take one, such as the Book of Progression and the Voter's Badges. */
    private static boolean recombobulates(SkyblockItem item, ItemUpgrades upgrades) {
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

    private static void stars(SkyblockItem item, Prices prices, ItemUpgrades upgrades, List<Missing> out) {
        var levels = upgrades == null ? List.<List<UpgradeCost>>of() : EssenceCosts.levels(item, upgrades);
        if (levels.isEmpty()) {
            if (item.isDungeonItem() && item.stars() < 5 && !ACCESSORIES.contains(plain(item.type()))) {
                out.add(new Missing(count("star", 5 - item.stars()), OptionalDouble.empty()));
            }
            return;
        }
        if (item.stars() >= levels.size()) return;
        int normal = upgrades.starCosts(item.id()).size();
        boolean master = item.stars() >= normal;
        // Master stars only count in Master Mode, so they are missing only once the player began to add them.
        if (master && item.stars() == normal) return;
        out.add(new Missing(count(master ? "master star" : "star", levels.size() - item.stars()),
                coins(levels.subList(item.stars(), levels.size()), prices)));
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
        if (!open.isEmpty()) out.add(new Missing(count("empty gem slot", open.size()), OptionalDouble.empty()));
        if (!locked.isEmpty()) out.add(new Missing(count("locked gem slot", locked.size()), coins(locked, prices)));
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
                price.isPresent() ? OptionalDouble.of(price.getAsDouble() * count) : price);
    }

    private static String count(String what, int count) {
        return count + " " + what + (count == 1 ? "" : "s");
    }
}
