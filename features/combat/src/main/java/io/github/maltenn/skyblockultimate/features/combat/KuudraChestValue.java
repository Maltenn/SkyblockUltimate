package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraChest.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraProfitPatterns.*;

import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import java.util.*;

final class KuudraChestValue {
    private KuudraChestValue() {}

    private static final Map<String, String> ITEMS = Map.of(
            "Aurora Staff", "RUNIC_STAFF", "Hellstorm Wand", "HELLSTORM_STAFF",
            "Dusty Travel Scroll to the Kuudra Skull", "NETHER_FORTRESS_BOSS_TRAVEL_SCROLL");
    private static final Map<String, String> BOOKS = Map.of(
            "Strong Vitality", "STRONG_MANA", "Vivacious Vitality", "FEROCIOUS_MANA",
            "Hardened Vitality", "HARDENED_MANA", "Vampiric Vitality", "MANA_VAMPIRE",
            "Fatal Tempo", "ULTIMATE_FATAL_TEMPO", "Inferno", "ULTIMATE_INFERNO");

    record Options(boolean essence, double bonus, String keyCost) {}
    record Line(String name, long coins) {}
    record Result(Chest chest, List<Line> lines, List<String> missing, Long value, Long cost,
                  String source, Long net, boolean npc) {
        boolean complete() { return net != null; }
        boolean best(long best) { return complete() && net == best; }
    }

    static double bonus(PetReading pet) {
        if (pet == null || !"Kuudra".equalsIgnoreCase(pet.name()) || pet.rarity() == null) return 0;
        return Math.clamp(pet.level(), 0, 100) * switch (pet.rarity()) {
            case COMMON -> 0.10;
            case UNCOMMON, RARE -> 0.15;
            case EPIC, LEGENDARY -> 0.20;
            default -> 0;
        };
    }

    private static String id(String name) {
        return name.toUpperCase(Locale.ROOT).replace(' ', '_').replace("'", "");
    }

    private static String fallback(Drop drop) {
        if (drop.essence() != null) return "ESSENCE_" + id(drop.essence());
        if (drop.shard() != null) return "SHARD_" + id(drop.shard());
        if (matches(TEETH, drop.name())) return "KUUDRA_TEETH";
        if (matches(PEARL, drop.name())) return "HEAVY_PEARL";
        var book = BOOK.compiled().matcher(drop.name());
        if (!book.matches()) return ITEMS.get(drop.name());
        var level = BestiaryNumber.tier(book.group("level"));
        String name = book.group("name");
        return level.isEmpty() ? null : "ENCHANTMENT_" + BOOKS.getOrDefault(name, id(name)) + "_" + level.getAsInt();
    }

    private static OptionalDouble worth(Drop drop, Prices prices) {
        // Essence and shard icons may be stand-ins, including real items with unrelated ids.
        if (drop.stack() != null && drop.essence() == null && drop.shard() == null)
            return prices.worth(drop.stack());
        String key = prices.idForName(drop.name()).orElseGet(() -> fallback(drop));
        return key == null ? OptionalDouble.empty() : prices.worthOf(key);
    }

    static Result price(Chest chest, Prices prices, KeyBook book, Options options) {
        var lines = new ArrayList<Line>();
        var missing = new ArrayList<String>();
        double total = 0;
        for (var drop : chest.drops()) {
            if (drop.essence() != null && !options.essence()) continue;
            var unit = worth(drop, prices);
            if (unit.isEmpty() || drop.count() <= 0) {
                missing.add(drop.name());
                continue;
            }
            double amount = unit.getAsDouble() * drop.count();
            String label = drop.name() + (drop.count() > 1 ? " x" + drop.count() : "");
            if ("Crimson".equals(drop.essence()) && options.bonus() > 0) {
                amount *= 1 + options.bonus() / 100;
                label += " +" + KeyCard.compact(options.bonus()) + "%";
            }
            total += amount;
            if (Math.round(amount) != 0) lines.add(new Line(label, Math.round(amount)));
        }
        lines.sort(Comparator.comparingLong(Line::coins).reversed());
        Long value = missing.isEmpty() && !chest.drops().isEmpty() ? Math.round(total) : null;
        boolean npc = prices.valuation() == Valuation.NPC;
        Long cost = null;
        String source = "";
        if ((!chest.paid() && chest.free() && chest.key() == null) || options.keyCost().equals("off")) {
            cost = 0L;
        } else if (chest.paid() && chest.key() != null && !chest.free()) {
            var tier = chest.key();
            var offer = book.plan(tier, new KeyBook.Resources(Map.of(), null, false, null, prices)).offer();
            boolean coins = npc || options.keyCost().equals("coins");
            source = (offer.materialsRead() || offer.coins() != tier.coins ? "your shop" : "~ default")
                    + (coins ? " · coins only" : "");
            if (coins) cost = offer.coins();
            else {
                Double full = book.keyCost(tier, prices);
                if (full != null) cost = Math.round(full);
            }
        }
        if (cost == null) missing.add("Kuudra Key");
        Long net = value == null || cost == null ? null : value - cost;
        return new Result(chest, List.copyOf(lines), List.copyOf(missing), value, cost, source, net, npc);
    }
}
