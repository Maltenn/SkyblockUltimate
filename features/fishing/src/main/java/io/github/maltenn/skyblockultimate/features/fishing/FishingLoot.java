package io.github.maltenn.skyblockultimate.features.fishing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** What can come out of the water, by price key and by the name the sack message uses. Bait is never loot: a refund looks the same. */
final class FishingLoot {
    /**
     * @param compactsTo the name a compactor turns it into, or empty
     * @param worthId what it can be traded in for, or empty
     * @param npcOnly gear nobody buys: a lone listing says nothing about what it brings
     */
    record Item(String key, String name, String compactsTo, String worthId, int worthCount, boolean npcOnly) {}

    private static final Set<String> PETS = Set.of("BABY_YETI", "FLYING_FISH", "SQUID", "MEGALODON");
    private static final Map<String, Item> KEYS = new HashMap<>();
    private static final Map<String, Item> NAMES = new HashMap<>();
    private static final Set<String> PRODUCTS;

    static {
        load();
        for (Item item : KEYS.values()) NAMES.put(item.name().toLowerCase(Locale.ROOT), item);
        PRODUCTS = KEYS.values().stream().map(item -> item.compactsTo().toLowerCase(Locale.ROOT))
                .filter(name -> !name.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    private FishingLoot() {}

    static Optional<Item> find(String priceKey, String id, String name) {
        if (BaitReadings.bait(id)) return Optional.empty();
        Item item = KEYS.get(priceKey);
        if (item == null) item = KEYS.get(id);
        if (item != null) return Optional.of(item);
        int tier = priceKey.indexOf(';');
        // The list has the Common ones, the only ones that still drop as far as we know.
        if (tier > 0 && PETS.contains(priceKey.substring(0, tier))) {
            return Optional.of(new Item(priceKey, name, "", "", 0, false));
        }
        return Optional.empty();
    }

    static Optional<Item> byName(String name) {
        return Optional.ofNullable(NAMES.get(name.toLowerCase(Locale.ROOT)));
    }

    /** True when a compactor makes it, so a sack message can list it beside what went into it. */
    static boolean product(String name) {
        return PRODUCTS.contains(name.toLowerCase(Locale.ROOT));
    }

    private static void load() {
        String path = "/data/fishing/fishing_loot.csv";
        var stream = FishingLoot.class.getResourceAsStream(path);
        if (stream == null) throw new IllegalStateException("Missing " + path);
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            boolean header = false;
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#")) continue;
                if (!header) {
                    if (!line.equals("id,name,compacts_to,worth_id,worth_count,price")) throw new IllegalStateException(line);
                    header = true;
                    continue;
                }
                String[] c = line.split(",", -1);
                if (c.length != 6 || c[0].isBlank() || c[1].isBlank()) throw new IllegalStateException(line);
                var item = new Item(c[0], c[1], c[2], c[3], c[4].isEmpty() ? 0 : Integer.parseInt(c[4]), c[5].equals("npc"));
                if (KEYS.put(item.key(), item) != null) throw new IllegalStateException("Twice: " + line);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + path, e);
        }
        for (var fish : TrophyCatalog.all()) {
            for (TrophyTier tier : TrophyTier.values()) {
                String key = fish.idBase() + "_" + tier;
                var item = new Item(key, fish.name() + " " + tier, "", "MAGMA_FISH", fish.fillet().get(tier.ordinal()), false);
                for (String id : TrophyInventory.ids(fish, tier)) KEYS.put(id, item);
            }
        }
    }
}
