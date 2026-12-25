package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/** Counter-window income. Only actual rare finds use the longer active clock for each crop. */
final class FarmIncome {
    record Options(boolean bountiful, boolean mooshroom, boolean seeds, boolean rare) {}
    record Part(long coins, boolean estimated) {
        static final Part NONE = new Part(0, false);

        static Part of(double value, boolean estimate) {
            long coins = Math.round(value);
            return coins > 0 ? new Part(coins, estimate) : NONE;
        }
    }
    // Parts are net. Replanting explains the amount already removed from crop or estimated seeds.
    record Split(Part crop, Part bountiful, Part mooshroom, Part seeds, Part rare, long replanting, List<String> missing) {
        long total() {
            return crop.coins + bountiful.coins + mooshroom.coins + seeds.coins + rare.coins;
        }

        boolean estimated() {
            return replanting > 0 || crop.estimated || bountiful.estimated || mooshroom.estimated || seeds.estimated;
        }
    }

    static final class Harvest {
        private long millis;
        private final Map<String, Long> drops = new LinkedHashMap<>();
    }

    enum Drop {
        RED("RED_MUSHROOM", "Red Mushroom"), BROWN("BROWN_MUSHROOM", "Brown Mushroom"), SEED("SEEDS", "Seeds");

        final String id;
        final String name;

        Drop(String id, String name) {
            this.id = id;
            this.name = name;
        }

        static Drop of(String id) {
            return switch (id) {
                case "RED_MUSHROOM", "ENCHANTED_RED_MUSHROOM" -> RED;
                case "BROWN_MUSHROOM", "ENCHANTED_BROWN_MUSHROOM" -> BROWN;
                case "SEEDS", "ENCHANTED_SEEDS" -> SEED;
                default -> null;
            };
        }

        static long units(String id, long count) {
            return id.startsWith("ENCHANTED_") ? 160 * count : count;
        }

        double value(Prices prices, String source, double count, List<String> missing) {
            if (count <= 0) return 0;
            var plain = FarmingRate.price(prices, id, source);
            var enchanted = FarmingRate.price(prices, "ENCHANTED_" + id, source);
            if (plain.isEmpty() && enchanted.isEmpty()) missing.add(name);
            double compact = enchanted.orElse(0) / 160;
            return count * (this == SEED ? Math.max(plain.orElse(0), compact) : plain.orElse(compact));
        }
    }

    private record Gain(long time, Drop drop, long amount, boolean inventory, long from) {
        Gain(long time, Drop drop, long amount, boolean inventory) {
            this(time, drop, amount, inventory, time);
        }

        /** One amount for everything since {@code from}, unlike a pickup or a payment. */
        boolean sack() {
            return drop != null && !inventory;
        }

        /** The part of a summary that belongs to the time after {@code start}. */
        double since(long start) {
            return from >= start || time <= from ? amount : (double) amount * (time - start) / (time - from);
        }
    }
    private final ArrayDeque<Gain> gains = new ArrayDeque<>();
    private final Map<Drop, Long> excluded = new EnumMap<>(Drop.class);
    private final Map<Drop, Long> moved = new EnumMap<>(Drop.class);
    private final Map<Drop, Gain> pendingLoot = new EnumMap<>(Drop.class);
    private final Map<String, Harvest> harvests;
    private Harvest harvest;
    private boolean wheat;
    private boolean replenish;
    private boolean selfPlanted;
    private boolean mushroom;
    private boolean cow;
    private int level;
    private boolean bountiful;
    private long lastBreak;
    private long blockedUntil = Long.MIN_VALUE;
    private long since;
    private long cowSince;
    private long purseSince;
    private long lastSack;
    private boolean sackSeen;
    private double cowPerHour;

    FarmIncome(Map<String, Harvest> harvests) {
        this.harvests = harvests;
    }

    void tool(String crop, long now) {
        tool(crop, now, false);
    }

    void tool(String crop, long now, boolean replenish) {
        this.replenish = replenish;
        selfPlanted = switch (crop) {
            case "Carrot", "Potato", "Nether Wart", "Cocoa Beans", "Wild Rose", "Sunflower", "Moonflower" -> true;
            default -> false;
        };
        wheat = crop.equals("Wheat");
        mushroom = crop.equals("Mushroom");
        harvest = harvests.computeIfAbsent(crop, ignored -> new Harvest());
        since = now;
        lastBreak = Long.MIN_VALUE;
        gains.clear();
    }

    void reforge(boolean next, long now) {
        if (next != bountiful) {
            bountiful = next;
            purseSince = now;
            gains.removeIf(g -> g.drop == null);
        }
    }

    void pet(PetReading pet, long now) {
        boolean named = "Mooshroom Cow".equalsIgnoreCase(pet.name());
        if (pet.dismissed() && !pet.name().isEmpty() && !named) return;
        boolean next = named && !pet.dismissed();
        if (next != cow) {
            cow = next;
            level = 0;
            cowSince = now;
            gains.removeIf(g -> g.drop == Drop.RED || g.drop == Drop.BROWN);
        }
        if (cow && pet.level() > 0) level = Math.min(100, pet.level());
    }

    void harvest(long previous, long now) {
        long elapsed = now - previous;
        if (elapsed >= FarmingRate.IDLE.toMillis()) {
            gains.clear();
            since = now;
            elapsed = 1000;
        }
        harvest.millis += Math.max(0, elapsed);
        lastBreak = now;
    }

    private boolean farming(long now) {
        return harvest != null && lastBreak != Long.MIN_VALUE && now - lastBreak <= 2000;
    }

    void rare(String name, long now) {
        if (harvest != null && lastBreak != Long.MIN_VALUE && now - lastBreak < FarmingRate.IDLE.toMillis()) {
            harvest.drops.merge(name, 1L, Long::sum);
        }
    }

    void pest(long now) {
        blockedUntil = now + 2000;
    }

    void exclude(String id, long count, long now) {
        Drop drop = Drop.of(id);
        if (drop == null) return;
        long units = Drop.units(id, count);
        excluded.merge(drop, units, Long::sum);
        // Inventory may arrive just before the loot line.
        var iterator = gains.descendingIterator();
        while (iterator.hasNext()) {
            Gain gain = iterator.next();
            if (now - gain.time > 1000) break;
            if (gain.inventory && gain.drop == drop && gain.amount == units) {
                iterator.remove();
                return;
            }
        }
        // Fever and rare-drop chat can also precede the inventory packet.
        pendingLoot.put(drop, new Gain(now, drop, units, false));
    }

    void purse(long amount, boolean menu, long now) {
        if (bountiful && farming(now) && !menu && now > blockedUntil && amount > 1 && amount < 100_000) {
            gains.add(new Gain(now, null, amount, false));
        }
    }

    private boolean accepts(Drop drop) {
        return drop == Drop.SEED ? wheat : cow && !mushroom;
    }

    void inventory(String id, long count, long now) {
        Drop drop = Drop.of(id);
        if (drop == null || !accepts(drop) || !farming(now)) return;
        long units = Drop.units(id, count);
        Gain loot = pendingLoot.remove(drop);
        if (loot != null && now - loot.time <= 2000) units -= loot.amount;
        if (units > 0 && now > blockedUntil) gains.add(new Gain(now, drop, units, true));
    }

    /** Deposits can be made from older inventory, including through an open menu. */
    void removed(String id, long count) {
        Drop drop = Drop.of(id);
        if (drop != null && count > 0) moved.merge(drop, Drop.units(id, count), Long::sum);
    }

    /** A summary can include transfers of already counted pickups. Match quantities once per interval. */
    void sack(Map<Drop, Long> net, long seconds, long now) {
        long start = Math.max(lastSack, now - seconds * 1000);
        if (sackSeen && harvest != null && lastBreak != Long.MIN_VALUE && now - lastBreak < FarmingRate.IDLE.toMillis()) {
            for (var entry : net.entrySet()) {
                Drop drop = entry.getKey();
                if (!accepts(drop) || since > start || drop != Drop.SEED && cowSince > start) continue;
                long pickups = 0;
                for (Gain gain : gains) {
                    if (gain.inventory && gain.time > start && gain.drop == drop) pickups += gain.amount;
                }
                long amount = entry.getValue() - excluded.getOrDefault(drop, 0L)
                        - Math.max(pickups, moved.getOrDefault(drop, 0L));
                if (amount > 0) gains.add(new Gain(now, drop, amount, false, start));
            }
        }
        sackSeen = true;
        lastSack = now;
        excluded.clear();
        moved.clear();
    }

    private static double hourly(long start, long now) {
        return 3_600_000.0 / Math.max(1000, now - start);
    }

    /** Mushrooms an hour from the Mooshroom Cow at the last quote. They count for the Mushroom milestone. */
    double cowPerHour() {
        return cowPerHour;
    }

    Split quote(long now, long first, double cropsPerHour, double unitPrice, String crop, double bps,
                Prices prices, String source, Options options) {
        long start = Math.max(since, Math.max(first, now - FarmingRate.WINDOW.toMillis()));
        // Summaries come every 5 to 30 seconds. Rate them over the time up to the last one, or two of
        // them in one window count more than was farmed and a late one leaves none.
        long sackStart = Math.max(since, lastSack - FarmingRate.WINDOW.toMillis());
        boolean sacks = now - lastSack < 2 * FarmingRate.WINDOW.toMillis();
        gains.removeIf(g -> g.sack() ? !sacks || g.time <= sackStart : g.time < start);
        double picked = hourly(start, now), stored = hourly(sackStart, lastSack);
        double pickedCow = hourly(Math.max(start, cowSince), now), storedCow = hourly(Math.max(sackStart, cowSince), lastSack);
        long coins = 0;
        double red = 0, brown = 0, seeds = 0;
        long earliest = Long.MAX_VALUE, latest = Long.MIN_VALUE;
        long smallest = Long.MAX_VALUE, largest = 0;
        for (Gain gain : gains) {
            if (!gain.sack() && gain.time == start && start > since) continue;
            switch (gain.drop) {
                case null -> {
                    coins += gain.amount;
                    smallest = Math.min(smallest, gain.amount);
                    largest = Math.max(largest, gain.amount);
                    earliest = Math.min(earliest, gain.time);
                    latest = gain.time;
                }
                case RED -> red += gain.sack() ? gain.since(sackStart) * storedCow : gain.amount * pickedCow;
                case BROWN -> brown += gain.sack() ? gain.since(sackStart) * storedCow : gain.amount * pickedCow;
                case SEED -> seeds += gain.sack() ? gain.since(sackStart) * stored : gain.amount * picked;
            }
        }
        var missing = new ArrayList<String>();
        if (unitPrice < 0) missing.add(crop);
        double planted = replenish && bps > 0 ? bps * 3600 : 0;
        double kept = selfPlanted ? Math.max(0, cropsPerHour - planted) : cropsPerHour;
        Part primary = Part.of(kept * unitPrice, kept < cropsPerHour);
        // Round after pricing the kept items. Derive the row from the difference so it balances.
        long cost = Math.max(0, Math.round(cropsPerHour * unitPrice) - primary.coins());
        Part bonus = Part.NONE;
        if (options.bountiful && bountiful) {
            // Reject isolated jumps mixed with small regular payments. Packet cadence needs a recording.
            boolean steady = coins > 0 && latest - earliest >= 1000 && largest <= 3 * smallest;
            bonus = Part.of(steady ? coins * hourly(Math.max(start, purseSince), now) : cropsPerHour * 0.2, !steady);
        }
        Part mushrooms = Part.NONE;
        boolean estimate = red + brown == 0;
        double each = bps * 3600 * level / 200.0;
        cowPerHour = !cow || mushroom ? 0 : estimate ? 2 * each : red + brown;
        if (options.mooshroom && cow && !mushroom) {
            mushrooms = Part.of(Drop.RED.value(prices, source, estimate ? each : red, missing)
                    + Drop.BROWN.value(prices, source, estimate ? each : brown, missing), estimate);
        }
        Part grain = Part.NONE;
        if (options.seeds && wheat) {
            double count = seeds > 0 ? seeds : cropsPerHour * 1.5;
            double price = Drop.SEED.value(prices, source, 1, missing);
            grain = Part.of((seeds > 0 ? seeds : Math.max(0, count - planted)) * price, seeds == 0);
            if (seeds == 0) cost = Math.round(count * price) - grain.coins();
        }
        double rare = 0;
        if (options.rare) {
            for (var entry : harvest.drops.entrySet()) {
                OptionalDouble price = prices.idForName(entry.getKey()).map(id -> FarmingRate.price(prices, id, source))
                        .orElse(OptionalDouble.empty());
                if (price.isEmpty()) missing.add(entry.getKey());
                else rare += entry.getValue() * price.getAsDouble();
            }
        }
        return new Split(primary, bonus, mushrooms, grain,
                Part.of(rare * hourly(0, harvest.millis), false), cost, List.copyOf(missing));
    }
}
