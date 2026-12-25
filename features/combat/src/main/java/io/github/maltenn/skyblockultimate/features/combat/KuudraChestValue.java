package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraChest.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraProfitPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.*;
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

    record Options(boolean essence, double bonus, String keyCost, boolean compare, ItemUpgrades upgrades) {
        Options(boolean essence, double bonus, String keyCost) {
            this(essence, bonus, keyCost, false, null);
        }
    }
    record Salvage(long essence, double value, boolean estimate) {
        Long coins() {
            long rounded = Math.round(value);
            return rounded > 0 ? rounded : null;
        }
    }
    record Line(String name, long coins, Salvage salvage) {}
    record Result(Chest chest, List<Line> lines, List<String> missing, Long value, Long cost,
                  String source, Long net, boolean npc, Long salvageNet, boolean estimated) {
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
        if (drop.shard() != null) return ProductNames.shard(drop.shard());
        if (matches(TEETH, drop.name())) return "KUUDRA_TEETH";
        if (matches(PEARL, drop.name())) return "HEAVY_PEARL";
        var book = LineMatcher.once(BOOK, drop.name());
        if (book == null) return ITEMS.get(drop.name());
        var level = BestiaryNumber.tier(book.group("level"));
        String name = book.group("name");
        return level.isEmpty() ? null : "ENCHANTMENT_" + BOOKS.getOrDefault(name, id(name)) + "_" + level.getAsInt();
    }

    // UNVERIFIED: Odin Vesuvius.kt. Only for base armor missing from Hypixel's salvage data.
    private static final int[] ARMOR = {120, 138, 158, 182, 210, 240, 272, 308};
    private static final Set<String> SETS = Set.of("CRIMSON", "TERROR", "AURORA", "FERVOR", "HOLLOW");
    private static final Set<String> PIECES = Set.of("BOOTS", "LEGGINGS", "CHESTPLATE", "HELMET");
    private static final Set<String> GEAR = Set.of("MOLTEN_NECKLACE", "MOLTEN_CLOAK", "MOLTEN_BELT",
            "MOLTEN_BRACELET", "RUNIC_STAFF", "HOLLOW_WAND", "TORMENTOR", "KUUDRA_MANDIBLE");

    private static boolean upgraded(SkyblockItem item) {
        if (item.recombobulated() || !item.gems().isEmpty() || !item.enchantments().isEmpty()
                || item.hotPotatoBooks() > 0 || item.artOfWar()) return true;
        Object attributes = item.attributes().get("attributes");
        if (attributes == null) return false;
        if (!(attributes instanceof Map<?, ?> levels)) return true;
        for (var level : levels.values())
            if (!(level instanceof Number n) || n.doubleValue() != 1) return true;
        return false;
    }

    private static Salvage salvage(Drop drop, String key, Prices prices, ItemUpgrades upgrades) {
        if (key == null || drop.stars() < 0 || drop.stars() >= ARMOR.length) return null;
        int split = key.indexOf('_');
        boolean armor = split > 0 && SETS.contains(key.substring(0, split)) && PIECES.contains(key.substring(split + 1));
        if (!armor && !GEAR.contains(key) || drop.stack() != null && upgraded(drop.stack())) return null;
        var returns = upgrades == null ? List.<UpgradeCost>of() : upgrades.salvages(key);
        int base;
        if (returns.isEmpty()) {
            if (!armor) return null;
            base = ARMOR[drop.stars()];
        } else {
            if (drop.stars() != 0) return null;
            base = 0;
            for (var part : returns)
                if (part.kind() == UpgradeCost.Kind.ESSENCE && part.id().equals("ESSENCE_CRIMSON"))
                    base = part.amount();
            if (base <= 0) return null;
        }
        if (drop.count() > Long.MAX_VALUE / base) return null;
        long count = base * drop.count();
        double value = prices.worthOf("ESSENCE_CRIMSON").orElse(0) * count;
        return new Salvage(count, value, returns.isEmpty());
    }

    static Result price(Chest chest, Prices prices, KeyBook book, Options options) {
        var lines = new ArrayList<Line>();
        var missing = new ArrayList<String>();
        double total = 0;
        double gain = 0;
        boolean estimated = false;
        for (var drop : chest.drops()) {
            if (drop.essence() != null && !options.essence()) continue;
            if (drop.count() <= 0) {
                missing.add(drop.name());
                continue;
            }
            // Essence and shard icons may have unrelated stack ids.
            boolean gear = drop.essence() == null && drop.shard() == null;
            boolean stack = gear && drop.stack() != null;
            String key = stack ? drop.stack().id() : prices.idForName(drop.name()).orElseGet(() -> fallback(drop));
            var unit = stack ? prices.worth(drop.stack()) : key == null ? OptionalDouble.empty() : prices.worthOf(key);
            var salvage = options.compare() && gear ? salvage(drop, key, prices, options.upgrades()) : null;
            String label = drop.name() + (drop.count() > 1 ? " x" + drop.count() : "");
            if (unit.isEmpty()) {
                missing.add(drop.name());
                if (salvage != null) lines.add(new Line(label, 0, salvage));
                continue;
            }
            double amount = unit.getAsDouble() * drop.count();
            if ("Crimson".equals(drop.essence()) && options.bonus() > 0) {
                amount *= 1 + options.bonus() / 100;
                label += " +" + KeyCard.compact(options.bonus()) + "%";
            }
            total += amount;
            long sale = Math.round(amount);
            if (sale != 0 || salvage != null) lines.add(new Line(label, sale, salvage));
            // Pet and shard bonuses are only confirmed for direct drops.
            if (sale > 0 && salvage != null && salvage.coins() != null && salvage.coins() > sale) {
                gain += salvage.value() - amount;
                estimated |= salvage.estimate();
            }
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
        Long bestUse = net != null && Math.round(total + gain) > value ? Math.round(total + gain) - cost : null;
        return new Result(chest, List.copyOf(lines), List.copyOf(missing), value, cost, source, net, npc,
                bestUse, estimated);
    }
}
