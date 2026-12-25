package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** What the hoppers of this profile's minions held when each minion was last opened. */
final class HopperBook {
    static final int CAP = 64;
    private static final long DAY = 86_400_000;
    /** A hopper sells in batches, so a shorter time says little about a day. */
    private static final long MEASURE = 10 * 60_000;

    /**
     * @param coins held at {@code at}
     * @param baseCoins held at {@code baseAt}, where the running measurement began
     * @param perDay coins a day, 0 until measured
     */
    record Hopper(String minion, int tier, long coins, long at, long baseCoins, long baseAt, double perDay) {
        String label() {
            return minion.replaceFirst(" Minion$", "") + " " + Format.roman(tier);
        }
    }

    private final Map<String, Hopper> hoppers = new LinkedHashMap<>();

    static String key(Vec3 feet) {
        return (long) Math.floor(feet.x()) + " " + (long) Math.floor(feet.y() + .01) + " " + (long) Math.floor(feet.z());
    }

    void read(String key, String minion, int tier, long coins, long now) {
        var old = hoppers.remove(key);
        double perDay = 0;
        long baseCoins = coins;
        long baseAt = now;
        if (old != null && old.minion.equals(minion)) {
            perDay = old.perDay;
            // Fewer coins means somebody emptied it, and another tier earns at another speed.
            if (coins >= old.coins && tier == old.tier && now >= old.at) {
                baseCoins = old.baseCoins;
                baseAt = old.baseAt;
                if (now - baseAt >= MEASURE && coins > baseCoins) {
                    perDay = (double) (coins - baseCoins) / (now - baseAt) * DAY;
                }
            }
        }
        put(key, new Hopper(minion, tier, coins, now, baseCoins, baseAt, perDay));
    }

    /** Credits the coins to the hopper, or nothing when the amount cannot be this hopper's. */
    Optional<Hopper> emptied(String key, long coins, long now) {
        var old = hoppers.get(key);
        if (old == null || coins < old.coins - 1) return Optional.empty();
        read(key, old.minion, old.tier, coins, now);
        var full = hoppers.get(key);
        put(key, new Hopper(full.minion, full.tier, 0, now, 0, now, full.perDay));
        return Optional.of(full);
    }

    private void put(String key, Hopper hopper) {
        hoppers.remove(key);
        hoppers.put(key, hopper);
        while (hoppers.size() > CAP) hoppers.remove(hoppers.keySet().iterator().next());
    }

    Optional<Hopper> get(String key) {
        return Optional.ofNullable(hoppers.get(key));
    }

    boolean remove(String key) {
        return hoppers.remove(key) != null;
    }

    Collection<Hopper> all() {
        return Collections.unmodifiableCollection(hoppers.values());
    }

    long coins() {
        return hoppers.values().stream().mapToLong(Hopper::coins).sum();
    }

    double perDay() {
        return hoppers.values().stream().mapToDouble(Hopper::perDay).sum();
    }

    /** Adds what was read before the profile was known. */
    void merge(HopperBook early) {
        early.hoppers.forEach((key, h) -> read(key, h.minion, h.tier, h.coins, h.at));
    }

    String encode() {
        return hoppers.entrySet().stream().map(e -> {
            var h = e.getValue();
            return String.join("\t", e.getKey(), h.minion, Integer.toString(h.tier), Long.toString(h.coins),
                    Long.toString(h.at), Long.toString(h.baseCoins), Long.toString(h.baseAt), Double.toString(h.perDay));
        }).collect(Collectors.joining("|"));
    }

    static HopperBook decode(String text) {
        var book = new HopperBook();
        for (String row : text.split("\\|")) {
            String[] f = row.split("\t", -1);
            if (f.length != 8 || !MinionCodec.valid(f[1])) continue;
            try {
                var h = new Hopper(f[1], Integer.parseInt(f[2]), Long.parseLong(f[3]), Long.parseLong(f[4]),
                        Long.parseLong(f[5]), Long.parseLong(f[6]), Double.parseDouble(f[7]));
                if (h.tier < 1 || h.tier > 12 || h.coins < 0 || h.baseCoins < 0
                        || !Double.isFinite(h.perDay) || h.perDay < 0) continue;
                book.put(f[0], h);
            } catch (NumberFormatException damaged) {
                // One bad row does not cost the others.
            }
        }
        return book;
    }
}
