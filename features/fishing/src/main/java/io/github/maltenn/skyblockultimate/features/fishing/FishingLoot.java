package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/** What counts as a fishing drop, and which of it was already counted when the sacks report it again. */
final class FishingLoot {
    /** Longer than the longest time one sack message covers. */
    private static final long REMEMBER_SECONDS = 60;
    private static final Set<String> IDS = new HashSet<>();
    /** Pets and runes: the part before the level or rarity. */
    private static final Set<String> KINDS = new HashSet<>();
    private static final Map<String, String> NAMES = new HashMap<>();
    /** Gear nobody buys: a lone listing says nothing about what it brings. */
    private static final Set<String> NPC_ONLY = new HashSet<>();

    static {
        var stream = FishingLoot.class.getResourceAsStream("/data/fishing/fishing_loot.csv");
        if (stream == null) throw new IllegalStateException("Missing fishing loot list");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            reader.readLine();
            for (String line; (line = reader.readLine()) != null;) {
                String[] cells = line.split(",", 3);
                String id = cells[0];
                int level = id.indexOf(';');
                if (level > 0) KINDS.add(id.substring(0, level + 1));
                else IDS.add(id);
                if (!cells[1].isEmpty()) NAMES.put(cells[1].toLowerCase(Locale.ROOT), id);
                if (cells[2].equals("npc")) NPC_ONLY.add(id);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the fishing loot list", e);
        }
    }

    private record Counted(String key, int[] left, Instant at) {}

    private final ArrayDeque<Counted> counted = new ArrayDeque<>();
    private final Map<String, Instant> crafted = new HashMap<>();

    static boolean known(String id, String priceKey) {
        if (IDS.contains(id) || IDS.contains(priceKey) || id.startsWith("TROPHY_FISH_")
                || TrophyInventory.fillet(id).isPresent()) return true;
        int level = priceKey.indexOf(';');
        return level > 0 && KINDS.contains(priceKey.substring(0, level + 1));
    }

    /** The id behind a sack row, empty for what fishing does not give. Bait only moves in and out of its sack. */
    static Optional<String> fromSack(String name, Prices prices) {
        String id = NAMES.get(name.toLowerCase(Locale.ROOT));
        if (id == null) id = prices.idForName(name).filter(found -> known(found, found)).orElse(null);
        return Optional.ofNullable(id).filter(found -> !found.endsWith("_BAIT"));
    }

    /** A price that is not the market's: the fillet for a Trophy Fish, the NPC for gear nobody buys. */
    static OptionalDouble ownPrice(Prices prices, String key) {
        if (NPC_ONLY.contains(key)) return OptionalDouble.of(prices.npcSell(key).orElse(0));
        var fillet = TrophyInventory.fillet(key);
        if (fillet.isEmpty()) return OptionalDouble.empty();
        double one = FishingProfit.price(prices, "MAGMA_FISH");
        return OptionalDouble.of(fillet.getAsInt() * one);
    }

    /** This many were counted from the inventory or a chat line and may still reach the sacks. */
    void counted(String key, int count, Instant now) {
        if (count > 0) counted.addLast(new Counted(key, new int[] {count}, now));
    }

    void crafted(String name, Instant now) {
        crafted.put(name.toLowerCase(Locale.ROOT), now);
    }

    /** How many of a sack row are new. */
    int fresh(String key, String name, int count, Instant now) {
        Instant oldest = now.minusSeconds(REMEMBER_SECONDS);
        crafted.values().removeIf(at -> at.isBefore(oldest));
        if (crafted.containsKey(name.toLowerCase(Locale.ROOT))) return 0;
        int left = count;
        for (Iterator<Counted> it = counted.iterator(); it.hasNext();) {
            var entry = it.next();
            if (entry.at.isBefore(oldest)) {
                it.remove();
                continue;
            }
            if (left == 0 || !entry.key.equals(key)) continue;
            int same = Math.min(left, entry.left[0]);
            left -= same;
            entry.left[0] -= same;
            if (entry.left[0] == 0) it.remove();
        }
        return left;
    }

    void clear() {
        counted.clear();
        crafted.clear();
    }
}
