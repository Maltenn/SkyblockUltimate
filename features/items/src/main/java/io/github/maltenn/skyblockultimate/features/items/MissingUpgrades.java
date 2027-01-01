package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EssenceCosts;
import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.estimate.PartPrice;
import io.github.maltenn.skyblockultimate.api.estimate.SocketedGem;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeParts;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.items.UpgradeWorth.Gain;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The upgrades a type of item takes and this one lacks, first what makes it better at its job for the fewest coins
 * ({@link UpgradeWorth}), then what nobody can rate, cheapest first. What does nothing for the job is left out.
 * Which type takes what is what each upgrade's own description says.
 */
final class MissingUpgrades {
    private static final Set<String> WEAPONS = Set.of("SWORD", "LONGSWORD", "BOW");
    private static final Set<String> ARMOR = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
    private static final Set<String> ACCESSORIES = Set.of("ACCESSORY", "HATCESSORY");
    private static final Set<String> OTHERS = Set.of("GAUNTLET", "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET",
            "PICKAXE", "DRILL", "AXE", "SHOVEL", "FARMING TOOL", "FISHING ROD", "WAND", "VACUUM");
    private static final Set<String> TUNED = Set.of("ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID");
    private static final String STAR = " star";
    private static final String MORE_STARS = " more star";
    private static final int HOT_POTATO = 10;
    private static final int FUMING = 5;

    /** From here on a part that cannot be rated is for an item that has the rest already. */
    static final double DEAR = 20e6;
    /**
     * Below this gain for a million coins nobody buys it, not even for a finished piece: about what The Art of Peace
     * gives (docs/research/upgrade-value.md).
     */
    static final double POOR = 0.01;
    private static final List<String> COMBAT = List.of("RUBY", "AMETHYST", "SAPPHIRE", "JASPER", "ONYX", "OPAL");
    private static final List<String> MINING = List.of("JADE", "AMBER", "TOPAZ");
    private static final Map<String, String> BETTER_GEM = Map.of("ROUGH", "FINE", "FLAWED", "FINE",
            "FINE", "FLAWLESS", "FLAWLESS", "PERFECT");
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
     * @param gain what it does for the job of the piece, empty when nobody can say
     */
    record Missing(String label, OptionalDouble coins, Kind kind, Map<String, Long> parts, String how, Optional<Gain> gain) {
        Missing {
            parts = Map.copyOf(parts);
        }

        Missing(String label, OptionalDouble coins, Kind kind, Map<String, Long> parts, String how) {
            this(label, coins, kind, parts, how, Optional.empty());
        }

        Missing worth(Optional<Gain> known) {
            return new Missing(label, coins, kind, parts, how, known);
        }

        Missing worth(UpgradeWorth worth, Gain known) {
            return worth.known() ? worth(Optional.of(known)) : this;
        }

        /** The gain for a million coins. Without a market the gain alone. */
        double value(boolean market) {
            double percent = gain.map(Gain::percent).orElse(0.0);
            return market ? percent * 1e6 / Math.max(1, coins.orElse(Double.MAX_VALUE)) : percent;
        }

        /** Whether it is not worth a line: it does nothing for the job, or next to nothing for its price. */
        boolean poor(boolean market) {
            if (gain.isEmpty() || kind == Kind.CHOICE) return false;
            return !gain.get().useful() || market && coins.isPresent() && value(true) < POOR;
        }

        /** The gain in words, empty when nobody can say. */
        String does() {
            return gain.map(Gain::text).orElse("");
        }

        boolean last() {
            return kind == Kind.LAST;
        }

        Missing as(Kind other) {
            return new Missing(label, coins, other, parts, how, gain);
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
            new Extra("AXE", "Wood Singularity", 1), new Extra("WAND", "Mana Disintegrator", 10),
            new Extra("DRILL", "Divan coating", 1));

    /** What one of each gives, from its own description. */
    private static final Map<String, Map<String, Double>> GIVES = Map.of("Farming for Dummies", Map.of("farming_fortune", 1.0),
            "Bookworm", Map.of("vacuum", 20.0), "Wet Book", Map.of("fishing_speed", 1.0),
            "Polarvoid", Map.of("mining_speed", 10.0, "mining_fortune", 1.0), "Wood Singularity", Map.of("foraging_fortune", 25.0),
            "Mana Disintegrator", Map.of("mana", 1.0), "Divan coating", Map.of("mining_speed", 500.0),
            "Art of Peace", Map.of("health", 40.0), "Transmission Tuner", Map.of("range", 1.0));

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
        return unsorted(item, type, prices, upgrades, OptionalLong.empty(), UpgradeWorth.of(item, type));
    }

    /** @param mining the player's Mining level, for the reforge stones; unknown rules nothing out */
    static List<Missing> unsorted(SkyblockItem item, String type, Prices prices, ItemUpgrades upgrades, OptionalLong mining,
                                  UpgradeWorth worth) {
        return unsorted(item, type, prices, upgrades, mining, worth, List.of());
    }

    static List<Missing> unsorted(SkyblockItem item, String type, Prices prices, ItemUpgrades upgrades, OptionalLong mining,
                                  UpgradeWorth worth, Collection<SkyblockItem> carried) {
        boolean weapon = WEAPONS.contains(type);
        boolean armor = ARMOR.contains(type);
        List<Missing> out = new ArrayList<>();
        if (!item.recombobulated() && recombobulates(item, upgrades)) {
            out.add(part("Recombobulator", 1, "RECOMBOBULATOR_3000", prices).worth(worth.rarityUp()));
        }
        stone(item, worth, prices, mining, out);
        // Only the line says so: accessories, wands and some gear take none.
        if (reforges(item)) {
            out.add(new Missing("Reforge", OptionalDouble.of(ReforgeTable.ROLL_COST), Kind.FEE, Map.of(), ""));
        }
        if (weapon || armor) {
            int hot = HOT_POTATO - Math.min(HOT_POTATO, item.hotPotatoBooks());
            int fuming = FUMING - Math.clamp(item.hotPotatoBooks() - HOT_POTATO, 0, FUMING);
            if (hot > 0) out.add(potatoes("Hot Potato Book", hot, "HOT_POTATO_BOOK", weapon, worth, prices));
            if (fuming > 0) out.add(potatoes("Fuming Potato Book", fuming, "FUMING_POTATO_BOOK", weapon, worth, prices));
        }
        if (weapon && !item.artOfWar()) {
            out.add(part("The Art of War", 1, "THE_ART_OF_WAR", prices).worth(worth, worth.stat("strength", 5)));
        }
        if (armor) extra(item, new Extra(type, "Art of Peace", 1), worth, prices, out);
        if (TUNED.contains(ReforgeJobs.plainId(item))) extra(item, new Extra(type, "Transmission Tuner", 4), worth, prices, out);
        for (Extra extra : EXTRAS) {
            if (extra.type().equals(type)) extra(item, extra, worth, prices, out);
        }
        if (type.equals("DRILL")) ToolParts.drill(item, worth, prices, out, carried);
        if (type.equals("FISHING ROD")) ToolParts.line(item, worth, prices, out);
        int efficiency = item.enchantments().getOrDefault("efficiency", 0);
        if ((type.equals("PICKAXE") || type.equals("DRILL")) && efficiency >= 5 && efficiency < 10) {
            out.add(part("Silex", 10 - efficiency, prices.idForName("Silex").orElse("SIL_EX"), prices)
                    .worth(worth, worth.stat("mining_speed", 20.0 * (10 - efficiency))));
        }
        if (ACCESSORIES.contains(type) && item.attribute("talisman_enrichment").isEmpty()
                && item.rarity().filter(r -> r == Rarity.LEGENDARY || r == Rarity.MYTHIC).isPresent()) {
            out.add(new Missing("Enrichment", OptionalDouble.empty(), Kind.CHOICE, Map.of(), ""));
        }
        stars(item, worth, prices, upgrades, out);
        gemSlots(item, worth, prices, upgrades, out);
        betterGems(item, worth, prices, out);
        return out;
    }

    /** The most gain per coin first, but nothing before what the game asks for first, and without what does nothing. */
    static List<Missing> sorted(List<Missing> steps, Prices prices) {
        boolean market = prices.valuation() == Valuation.MARKET;
        List<Missing> out = new ArrayList<>();
        for (Missing step : steps) {
            if (step.poor(market)) continue;
            out.add(market && step.gain().isEmpty() && step.coins().orElse(0) >= DEAR ? step.as(Kind.LAST) : step);
        }
        // A roll at the Blacksmith costs next to nothing and everything else builds on the reforge.
        out.sort(Comparator.comparing(Missing::last).thenComparing(step -> step.kind() == Kind.CHOICE)
                .thenComparing(step -> step.kind() != Kind.FEE).thenComparing(step -> market && step.coins().isEmpty())
                .thenComparing(step -> step.gain().isEmpty())
                .thenComparingDouble(step -> -(step.gain().isEmpty() ? 0 : step.value(market && step.coins().isPresent())))
                .thenComparingDouble(step -> step.coins().orElse(Double.MAX_VALUE)));
        after(out, "Hot Potato", "Fuming Potato");
        after(out, STAR, MORE_STARS);
        return out;
    }

    /** Whether it could have a reforge and has none. */
    static boolean reforges(SkyblockItem item) {
        return item.reforge().isEmpty() && item.lore().stream()
                .anyMatch(line -> ReforgePatterns.CAN_REFORGE.compiled().matcher(line.strip()).matches());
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
    static boolean recombobulates(SkyblockItem item, ItemUpgrades upgrades) {
        var rarity = item.rarity().orElse(Rarity.COMMON);
        // Nothing stands above Very Special. An accessory is recombobulated for its Accessory Power, and one that is
        // Mythic already gains none: Special ones count for nothing (0.27.3).
        if (rarity == Rarity.VERY_SPECIAL || ACCESSORIES.contains(plain(item.type()))
                && AccessoryPower.recomb(rarity, item.id()) <= 0) return false;
        return upgrades == null || upgrades.facts(item.id()).flatMap(CatalogFacts::recombobulatable).orElse(true);
    }

    private static Missing potatoes(String label, int count, String id, boolean weapon, UpgradeWorth worth, Prices prices) {
        return part(label, count, id, prices).worth(worth, worth.stats(weapon
                ? Map.of("damage", 2.0 * count, "strength", 2.0 * count) : Map.of("health", 4.0 * count, "defense", 2.0 * count)));
    }

    /** The reforge stone the piece should have for its job, when there is no doubt about it ({@link ReforgeVerdict}). */
    private static void stone(SkyblockItem item, UpgradeWorth worth, Prices prices, OptionalLong mining, List<Missing> out) {
        if (!worth.known() || worth.utility()) return;
        // The verdict reads the whole piece. Most have their stone already, or a job no stone is best for.
        var row = ReforgeJobs.row(item, worth.job());
        if (row.isEmpty() || row.get().stones().isEmpty()) return;
        var now = ReforgeAdvice.current(item);
        if (now.isPresent() && row.get().good(now.get()) && (now.get().stone().isPresent() || !row.get().stoneFirst())) return;
        var cata = ReforgeJobs.cata(item);
        var verdict = ReforgeVerdict.of(item, prices, mining, cata);
        if (verdict.state() != ReforgeVerdict.State.BETTER) return;
        var best = verdict.better().stream().filter(option -> option.reforge().stone().isPresent()).findFirst();
        if (best.isEmpty()) return;
        var stone = best.get().reforge();
        var gain = worth.reforge(verdict.current(), stone, cata.orElse(0));
        // What the stone does besides its stats is not counted, so a loss says nothing.
        if (!gain.useful()) return;
        String name = stone.stone().orElseThrow();
        var id = prices.idForName(name);
        out.add(new Missing(stone.name() + " reforge", best.get().cost(), Kind.STEP,
                id.map(part -> Map.of(part, 1L)).orElse(Map.of()), name, Optional.of(gain)));
    }

    static List<Missing> wetBooks(SkyblockItem item, UpgradeWorth worth, Prices prices) {
        var out = new ArrayList<Missing>();
        for (Extra extra : EXTRAS) {
            if (extra.type().equals("FISHING ROD")) extra(item, extra, worth, prices, out, true);
        }
        return out;
    }

    private static void extra(SkyblockItem item, Extra extra, UpgradeWorth worth, Prices prices, List<Missing> out) {
        extra(item, extra, worth, prices, out, false);
    }

    private static void extra(SkyblockItem item, Extra extra, UpgradeWorth worth, Prices prices, List<Missing> out, boolean partial) {
        for (var row : UpgradeTable.load().rows()) {
            if (!row.label().equals(extra.label())) continue;
            Object value = row.value(item);
            int have = value == null ? 0 : UpgradeParts.number(value, row.read().equals("flag"));
            if (have < extra.full()) {
                int max = extra.full() - Math.max(0, have);
                for (int lacks = partial ? 1 : max; lacks <= max; lacks++) {
                    int copies = lacks;
                    var more = new HashMap<String, Double>();
                    GIVES.getOrDefault(extra.label(), Map.of()).forEach((stat, amount) -> more.put(stat, amount * copies));
                    String id = extra.label().equals("Divan coating") ? "DIVAN_POWDER_COATING" : prices.idForName(row.item()).orElse("");
                    out.add(part(row.item(), lacks, id, prices).worth(worth, worth.stats(more)));
                }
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
    static boolean unconverted(SkyblockItem item, ItemUpgrades upgrades) {
        return !item.isDungeonItem() && item.stars() == 0 && upgrades.dungeonConvertible(item.id());
    }

    /** Ten percent of its own stats in the Catacombs for a dungeon item, two everywhere for others, five for a master star. */
    static Missing rated(Missing stars, int count, SkyblockItem item, UpgradeWorth worth, boolean master) {
        var gain = worth.own(count * worth.star(master ? 5 : item.isDungeonItem() ? 10 : 2));
        return (master && gain.isEmpty() ? stars.as(Kind.LAST) : stars).worth(gain);
    }

    private static void stars(SkyblockItem item, UpgradeWorth worth, Prices prices, ItemUpgrades upgrades, List<Missing> out) {
        var levels = upgrades == null ? List.<List<UpgradeCost>>of() : EssenceCosts.levels(item, upgrades);
        int have = item.stars();
        if (levels.isEmpty()) {
            if (item.isDungeonItem() && have < 5 && !ACCESSORIES.contains(plain(item.type()))) {
                out.add(rated(new Missing(count("star", 5 - have), OptionalDouble.empty(), Kind.STEP, Map.of(), ""), 5 - have, item, worth, false));
            }
            return;
        }
        if (have >= levels.size() || unconverted(item, upgrades)) return;
        int normal = upgrades.starCosts(item.id()).size();
        if (have >= normal) {
            // Master stars only count in Master Mode, so they are missing only once the player began to add them.
            if (have > normal) {
                out.add(rated(stars("master star", have, levels.size(), levels, prices), levels.size() - have, item, worth, true));
            }
            return;
        }
        // The first three are cheap, the last two are not.
        int cheap = item.isDungeonItem() && normal == 5 && have < 3 ? 3 : have + 1;
        if (cheap < 5 && normal == 5 && have >= 3) cheap = 5;
        out.add(rated(stars("star", have, cheap, levels, prices), cheap - have, item, worth, false));
        if (cheap < normal) out.add(rated(stars("more star", cheap, normal, levels, prices), normal - cheap, item, worth, false));
    }

    static Missing stars(String what, int from, int to, List<List<UpgradeCost>> levels, Prices prices) {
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
    private static void gemSlots(SkyblockItem item, UpgradeWorth worth, Prices prices, ItemUpgrades upgrades, List<Missing> out) {
        Set<String> open = new HashSet<>();
        item.unlockedGemSlots().forEach(slot -> open.add(slot.toUpperCase(Locale.ROOT)));
        List<List<UpgradeCost>> locked = new ArrayList<>();
        var behind = new ArrayList<String>();
        if (upgrades != null) {
            upgrades.gemSlotCosts(item.id()).forEach((slot, cost) -> {
                if (cost.isEmpty()) open.add(slot);
                else if (!open.contains(slot) && !item.gems().containsKey(slot)) {
                    locked.add(cost);
                    behind.add(slot);
                }
            });
        }
        open.removeAll(item.gems().keySet());
        if (!open.isEmpty()) out.add(gems(open, worth, prices));
        if (!locked.isEmpty()) {
            // Worth what a Fine gem in it gives.
            out.add(new Missing(count("locked gem slot", locked.size()), coins(locked, prices), Kind.STEP, Map.of(), "")
                    .worth(gems(Set.copyOf(behind), worth, prices).gain()));
        }
    }

    /** The next quality of each gem in the piece. The one that comes out is not counted against it. */
    private static void betterGems(SkyblockItem item, UpgradeWorth worth, Prices prices, List<Missing> out) {
        if (!worth.known()) return;
        SocketedGem.counts(item).forEach((gem, count) -> {
            String better = BETTER_GEM.get(gem.quality());
            if (better == null) return;
            var next = new SocketedGem(better, gem.type());
            var one = worth.gem(gem.type(), gem.quality(), better);
            var price = PartPrice.of(next.id(), prices).coins();
            out.add(new Missing((count == 1 ? "" : count + " ") + next.name(),
                    price.isPresent() ? OptionalDouble.of(price.getAsDouble() * count) : price, Kind.STEP,
                    Map.of(next.id(), (long) count), "", Optional.of(count == 1 ? one : worth.times(one, count))));
        });
    }

    /**
     * Fine gems in those slots, for each the one that does most for the job, else the cheapest that fits. A slot of a
     * kind nobody knows leaves all of it unpriced.
     */
    private static Missing gems(Set<String> slots, UpgradeWorth worth, Prices prices) {
        Map<String, Long> parts = new HashMap<>();
        boolean choice = false;
        double coins = 0;
        double percent = 0;
        Gain first = Gain.NONE;
        for (String slot : slots) {
            int cut = slot.lastIndexOf('_');
            String kind = cut < 0 ? slot : slot.substring(0, cut);
            List<String> fit = GEMS.getOrDefault(kind, List.of(kind));
            Gain most = Gain.NONE;
            for (String gem : fit) {
                Gain gain = worth.gem(gem, "", "FINE");
                if (gain.percent() <= most.percent()) continue;
                most = gain;
                fit = List.of(gem);
            }
            percent += most.percent();
            if (most.percent() > first.percent()) first = most;
            choice |= fit.size() > 1;
            double best = Double.MAX_VALUE;
            for (String gem : fit) best = Math.min(best, PartPrice.of(fine(gem), prices).coins().orElse(Double.MAX_VALUE));
            coins = best == Double.MAX_VALUE ? Double.NaN : coins + best;
            if (fit.size() == 1) parts.merge(fine(fit.getFirst()), 1L, Long::sum);
        }
        return new Missing(count("empty gem slot", slots.size()),
                Double.isNaN(coins) ? OptionalDouble.empty() : OptionalDouble.of(coins), choice ? Kind.FROM : Kind.STEP,
                choice || Double.isNaN(coins) ? Map.of() : parts, parts.size() == 1 && !choice
                        ? Part.name(parts.keySet().iterator().next().replace("_GEM", "")) : "Fine")
                .worth(worth, percent == 0 ? Gain.NONE : worth.times(first, percent / first.percent()));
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
