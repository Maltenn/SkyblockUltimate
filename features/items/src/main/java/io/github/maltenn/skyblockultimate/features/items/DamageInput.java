package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.features.items.DamageModel.Style;
import io.github.maltenn.skyblockultimate.features.items.DamagePets.Pet;
import io.github.maltenn.skyblockultimate.features.items.PowerStoneReading.Power;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Everything the damage page knows about one player. What was never seen is empty and named in {@link #unread}.
 *
 * @param weapon the last weapon held, {@code null} for none
 * @param armor the last armor for fighting
 * @param equipment necklace, cloak, belt and gloves, empty when they were never read
 * @param skills level by the skill's name in lower case
 * @param essence levels of the essence shop perks by name, only those read
 * @param tuning Tuning Points by stat
 * @param catacombs the Catacombs level, 0 when unknown
 * @param home ids of what else the player has, in the inventory, the wardrobe and the storage, as far as it was seen
 */
record DamageInput(SkyblockItem weapon, List<SkyblockItem> armor, Optional<List<SkyblockItem>> equipment,
                   Optional<DamageStats.Body> body, Optional<AttributeLevels> attributes, Map<String, Long> skills,
                   Map<String, Integer> essence, Accessories accessories, Map<String, Integer> tuning, long points,
                   Style style, DamageTarget target, int catacombs, Pets pets, Set<String> home) {
    /**
     * @param out the pet that is out, empty when unknown
     * @param menu distinct copies from the Pets menu, empty when it was never read
     * @param bank coins in the bank, for the one pet that counts them
     */
    record Pets(Optional<Pet> out, Optional<List<Pet>> menu, double bank) {
        static final Pets UNKNOWN = new Pets(Optional.empty(), Optional.empty(), 0);

        List<Pet> owned() {
            return menu.orElse(List.of());
        }
    }

    /**
     * @param power Accessory Power, 0 when unknown
     * @param climbs the ways to more of it, the best for the coins first, each after the ones before it
     */
    record Accessories(long power, String selected, PowerStoneBook book, List<Climb> climbs) {
        static final Accessories UNKNOWN = new Accessories(0, "", new PowerStoneBook(), List.of());

        /** @param slot whether it takes a new slot of the bag */
        record Climb(String icon, String name, int gain, OptionalDouble coins, boolean slot) {
        }

        Optional<Power> chosen() {
            return scaled(selected);
        }

        /** A power's stats at the player's Accessory Power. */
        Optional<Power> scaled(String name) {
            var sample = book.powers.get(PowerStoneReading.key(name));
            if (name.isEmpty() || sample == null || !sample.power().hasStats()) return Optional.empty();
            return Optional.of(power <= 0 ? sample.power() : PowerStoneMath.rescale(sample.power(), sample.mp(), power));
        }
    }

    /** What one Tuning Point gives, from the game's own menu. */
    static final Map<String, Double> TUNES = Map.of("health", 5.0, "defense", 1.0, "strength", 1.0, "crit_damage", 1.0, "crit_chance", .2,
            "attack_speed", .3, "intelligence", 2.0);
    /** Attack Speed counts in whole ticks between two hits, so a few points of it can do nothing: never advised. */
    static final List<String> ADVISED = List.of("strength", "crit_damage", "crit_chance", "intelligence");

    static Style style(SkyblockItem weapon) {
        if (weapon == null) return Style.MELEE;
        String type = MissingUpgrades.type(weapon);
        if (type.equals("BOW")) return Style.ARROWS;
        return UpgradeWorth.job(weapon, type).equals("mage") ? Style.ABILITY : Style.MELEE;
    }

    private static final List<String> WEAPONS = List.of("SWORD", "LONGSWORD", "BOW", "GAUNTLET", "WAND");
    private static final List<String> FIGHTS = List.of("damage", "mage", "tank");

    /** Whether it is a weapon at all. What only moves the player is none. */
    static boolean weapon(SkyblockItem item) {
        return swings(item) && !UpgradeWorth.job(item, MissingUpgrades.type(item)).equals("utility");
    }

    /** Whether it can be fought with, for somebody who has nothing better. */
    static boolean swings(SkyblockItem item) {
        return WEAPONS.contains(MissingUpgrades.type(item)) && DamageStats.full(item).containsKey("damage");
    }

    /** Whether a piece of armor is for fighting. Plain armor of the first hours is. */
    static boolean fights(SkyblockItem piece) {
        String type = MissingUpgrades.type(piece);
        if (type.isEmpty()) return false;
        String job = UpgradeWorth.job(piece, type);
        return job.isEmpty() || FIGHTS.contains(job);
    }

    List<SkyblockItem> gear() {
        var gear = new ArrayList<SkyblockItem>(9);
        if (weapon != null) gear.add(weapon);
        gear.addAll(armor);
        equipment.ifPresent(gear::addAll);
        return gear;
    }

    Map<String, Integer> levels() {
        return attributes.map(DamageAttributes::levels).orElse(Map.of());
    }

    /** What the Combat level adds: 4% a level up to 50, 1% after it. */
    static double combat(long level) {
        return 4.0 * Math.min(50, level) + Math.max(0, level - 50);
    }

    static Map<String, Double> stats(Power power) {
        var stats = new HashMap<String, Double>();
        for (var part : List.of(power.stats(), power.unique())) {
            part.values().forEach(stat -> stats.merge(DamageStats.key(stat.name()), stat.amount(), Double::sum));
        }
        return stats;
    }

    static Map<String, Double> tuned(Map<String, Integer> points) {
        var stats = new HashMap<String, Double>();
        points.forEach((stat, count) -> {
            if (TUNES.containsKey(stat)) stats.put(stat, count * TUNES.get(stat));
        });
        return stats;
    }

    double bank() {
        return pets.bank();
    }

    DamageModel model() {
        var stats = new HashMap<String, Double>();
        if (body.isPresent()) {
            merge(stats, body.get().stats());
            // The menu counted the pet that was out then.
            var then = Pet.decode(body.get().pet());
            if (then.isPresent() && pets.out().isPresent() && !then.equals(pets.out())) {
                var before = then.get();
                var now = pets.out().get();
                // A legacy snapshot may already include this item. On the same pet assume it stayed put.
                if (before.type().equals(now.type()) && before.effective() == now.effective()) {
                    if (before.item().equals(Pet.UNKNOWN)) before = new Pet(now.type(), now.tier(), before.level(), now.item());
                    if (now.item().equals(Pet.UNKNOWN)) now = new Pet(before.type(), before.tier(), now.level(), before.item());
                }
                DamagePets.stats(before).forEach((stat, amount) -> stats.merge(stat, -amount, Double::sum));
                merge(stats, DamagePets.stats(now));
            }
        } else {
            merge(stats, DamageStats.base());
            equipment.ifPresent(pieces -> merge(stats, DamageStats.sum(pieces)));
            stats.merge("crit_chance", .5 * skills.getOrDefault("combat", 0L), Double::sum);
            stats.merge("strength", 2.0 * skills.getOrDefault("foraging", 0L), Double::sum);
            stats.merge("intelligence", 2.0 * (skills.getOrDefault("enchanting", 0L) + skills.getOrDefault("alchemy", 0L)),
                    Double::sum);
            stats.merge("ability_damage", .5 * skills.getOrDefault("enchanting", 0L), Double::sum);
            accessories.chosen().ifPresent(power -> merge(stats, stats(power)));
            merge(stats, tuned(tuning));
            pets.out().ifPresent(pet -> merge(stats, DamagePets.stats(pet)));
        }
        merge(stats, DamageStats.sum(armor));
        if (weapon != null) merge(stats, DamageStats.full(weapon));
        body.ifPresent(seen -> aura(stats, seen));
        var given = DamageAttributes.gives(levels(), style, target, stats);
        double bonus = combat(skills.getOrDefault("combat", 0L)) + given.getOrDefault("any", 0.0);
        if (style != Style.ABILITY) bonus += given.getOrDefault("hit", 0.0);
        // Percent of a stat is in the menu's numbers already, Defense against one kind of mob never.
        var perks = pets.out().map(pet -> DamagePets.perks(pet, this)).orElse(Map.of());
        stats.put("ward", given.getOrDefault("ward", 0.0));
        stats.put("less", perks.getOrDefault("less", 0.0));
        bonus += perks.getOrDefault("any", 0.0) + (style == Style.ABILITY ? 0 : perks.getOrDefault("hit", 0.0));
        // The menu counted what attributes add to stats already.
        if (body.isEmpty()) {
            for (String stat : List.of("strength", "intelligence", "crit_damage", "attack_speed", "health", "defense")) {
                stats.merge(stat, given.getOrDefault(stat, 0.0), Double::sum);
            }
        }
        if (target == DamageTarget.SPIDERS) bonus += 3.0 * essence.getOrDefault("Bane", 0);
        if (target == DamageTarget.CATACOMBS) {
            stats.merge("strength", 10.0 * essence.getOrDefault("Strength Essence", 0), Double::sum);
            stats.merge("crit_damage", 10.0 * essence.getOrDefault("Critical Essence", 0), Double::sum);
            stats.merge("intelligence", 15.0 * essence.getOrDefault("Intelligence Essence", 0), Double::sum);
            stats.merge("health", 25.0 * essence.getOrDefault("Health Essence", 0), Double::sum);
            stats.merge("defense", 10.0 * essence.getOrDefault("Defense Essence", 0), Double::sum);
        }
        var shares = target.shares();
        for (var item : gear()) {
            for (var book : item.enchantments().entrySet()) {
                String id = book.getKey().toLowerCase(java.util.Locale.ROOT);
                for (var effect : UpgradeWorth.effects(id)) {
                    if (effect.stat().equals("any") || effect.stat().equals("hit") && style != Style.ABILITY) {
                        bonus += UpgradeWorth.counted(effect, id, book.getValue(), shares);
                    }
                }
            }
        }
        return new DamageModel(style, stats, bonus, 0,
                weapon == null ? DamageModel.Trait.PLAIN : DamageModel.trait(weapon));
    }

    /** A pet that gives percent of the player's own Health or Defense: its part in the menu goes with it, that of another one comes. */
    private void aura(Map<String, Double> stats, DamageStats.Body seen) {
        var then = Pet.decode(seen.pet());
        if (then.isEmpty() || pets.out().isEmpty() || then.equals(pets.out())) return;
        var change = new HashMap<String, Double>();
        for (String perk : List.of("health_percent", "defense_percent", "bulk", "fortress")) {
            change.put(perk, DamagePets.perks(pets.out().get(), this).getOrDefault(perk, 0.0) - DamagePets.perks(then.get(), this).getOrDefault(perk, 0.0));
        }
        var next = LifeModel.of(stats).with(change);
        stats.put("health", next.health());
        stats.put("defense", next.defense());
    }

    /** What the player survives, only from the numbers of the stats menu: too much of it comes from what nobody else can see. */
    Optional<LifeModel> life() {
        return body.filter(seen -> seen.stats().getOrDefault("health", 0.0) > 0).map(seen -> LifeModel.of(model().stats()));
    }

    private static void merge(Map<String, Double> into, Map<String, Double> more) {
        more.forEach((stat, amount) -> into.merge(stat, amount, Double::sum));
    }

    boolean oldItemUnknown() {
        return body.flatMap(seen -> Pet.decode(seen.pet())).filter(pet -> !pet.type().isEmpty() && pet.item().equals(Pet.UNKNOWN)).isPresent();
    }

    /** What the player can open to make the numbers exact, the one that matters most first. */
    List<String> unread() {
        var out = new ArrayList<String>();
        if (weapon == null) out.add("Hold your weapon once");
        if (body.isEmpty() || equipment.isEmpty()) out.add("Open /equipment with nothing in your hand");
        if (attributes.isEmpty() || !attributes.get().complete()) out.add("Open every page of the Attribute Menu");
        if (accessories.power() <= 0 || accessories.chosen().isEmpty()) out.add("Open your Accessory Bag and its Thaumaturgy");
        if (pets.menu().isEmpty()) out.add("Open every page of your Pets menu");
        else if (pets.out().isEmpty()) out.add("Take out your pet, open every Pets page");
        else if (pets.out().filter(pet -> !pet.type().isEmpty() && pet.item().equals(Pet.UNKNOWN)).isPresent()) {
            out.add("Open /pets to check your pet item");
        }
        if (oldItemUnknown()) out.add("Open /equipment again with your pet out");
        if (!skills.containsKey("combat")) out.add("Open your skills");
        return out;
    }
}
