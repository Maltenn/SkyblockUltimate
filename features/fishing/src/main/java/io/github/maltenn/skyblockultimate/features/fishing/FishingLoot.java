package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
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

/** Which items count as fishing loot, and what one brings. The list is data/fishing/fishing_loot.csv. */
final class FishingLoot {
    enum Kind {
        /** What the rod brings up all the time. */
        FISH,
        /** Given by sea creatures and little else. */
        DROP,
        /** Other mobs, mining, farming and foraging give it too. */
        COMMON,
        /** A drop to salvage or to sell to an NPC: Auction House listings ask many times what anybody pays. */
        GEAR
    }

    /**
     * @param name what chat and the sacks call it, empty when no source says it
     * @param worthId what it can be traded in for, or empty
     */
    private record Item(String key, String name, Kind kind, String worthId, int worthCount) {}

    /** They drop in every rarity, and a chat line does not say which. */
    private static final Set<String> PETS = Set.of("BABY_YETI", "FLYING_FISH", "GUARDIAN", "SQUID", "MEGALODON");
    private static final Map<String, Item> ITEMS = load();
    private static final Map<String, String> NAMES = ITEMS.values().stream()
            .filter(item -> !item.name().isEmpty() && !pet(item.key()))
            .collect(Collectors.toUnmodifiableMap(item -> item.name().toLowerCase(Locale.ROOT), Item::key));

    private final Prices prices;
    private final ItemUpgrades upgrades;

    /** @param upgrades null when the item list is not available */
    FishingLoot(Prices prices, ItemUpgrades upgrades) {
        this.prices = prices;
        this.upgrades = upgrades;
    }

    private static Map<String, Item> load() {
        var stream = FishingLoot.class.getResourceAsStream("/data/fishing/fishing_loot.csv");
        if (stream == null) throw new IllegalStateException("Missing the fishing loot list");
        var items = new HashMap<String, Item>();
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            boolean header = false;
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#")) continue;
                if (!header) {
                    if (!line.equals("id,name,kind,worth_id,worth_count")) throw new IllegalStateException(line);
                    header = true;
                    continue;
                }
                String[] c = line.split(",", -1);
                if (c.length != 5 || c[0].isBlank()) throw new IllegalStateException(line);
                var item = new Item(c[0], c[1], Kind.valueOf(c[2].toUpperCase(Locale.ROOT)), c[3],
                        c[4].isEmpty() ? 0 : Integer.parseInt(c[4]));
                if (items.put(item.key(), item) != null) throw new IllegalStateException("Twice: " + line);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the fishing loot list", e);
        }
        return Map.copyOf(items);
    }

    private static boolean pet(String key) {
        int tier = key.indexOf(';');
        return tier > 0 && PETS.contains(key.substring(0, tier));
    }

    /** Whether this is the name of a pet that fishing gives. */
    static boolean petName(String name) {
        return PETS.contains(name.toUpperCase(Locale.ROOT).replace(' ', '_'));
    }

    static Optional<Kind> kind(String key) {
        if (TrophyInventory.fillet(key) > 0) return Optional.of(Kind.FISH);
        if (pet(key)) return Optional.of(Kind.DROP);
        return Optional.ofNullable(ITEMS.get(key)).map(Item::kind);
    }

    /** The price key of a name in chat or in a sack message. */
    Optional<String> id(String name) {
        var trophy = TrophyInventory.id(name);
        if (trophy.isPresent()) return trophy;
        var known = named(name);
        if (known.isPresent()) return known;
        // A stat icon can stand in front of a gemstone.
        int start = 0;
        while (start < name.length() && !Character.isLetterOrDigit(name.codePointAt(start))) {
            start += Character.charCount(name.codePointAt(start));
        }
        String plain = name.substring(start);
        if (start > 0) known = named(plain);
        if (known.isPresent()) return known;
        if (plain.endsWith(" Bait")) return Optional.of(BaitReadings.id(plain)).filter(BaitReadings::bait);
        String upper = plain.toUpperCase(Locale.ROOT).replace("'", "").replace('-', '_').replace(' ', '_');
        if (upper.endsWith("_GEMSTONE")) return Optional.of(upper.substring(0, upper.length() - "STONE".length()));
        if (upper.endsWith("_SHARD")) {
            String product = "SHARD_" + upper.substring(0, upper.length() - "_SHARD".length());
            if (prices.bazaarSell(product).isPresent()) return Optional.of(product);
        }
        return Optional.empty();
    }

    /** Our list first: a shard's product and the fish have other names there than in the item list. */
    private Optional<String> named(String name) {
        return Optional.ofNullable(NAMES.get(name.toLowerCase(Locale.ROOT))).or(() -> prices.idForName(name));
    }

    /** What one brings by the best way to turn it into coins, or 0 when that is unknown. */
    double value(String key) {
        int fillet = TrophyInventory.fillet(key);
        Item item = ITEMS.get(key);
        double value = item != null && item.kind() == Kind.GEAR ? withoutListings(key) : FishingProfit.price(prices, key);
        if (fillet > 0) value = Math.max(value, fillet * FishingProfit.price(prices, "MAGMA_FISH"));
        if (item != null && item.worthCount() > 0) {
            value = Math.max(value, item.worthCount() * FishingProfit.price(prices, item.worthId()));
        }
        return Math.max(value, salvage(key));
    }

    private double withoutListings(String key) {
        double npc = prices.npcSell(key).orElse(0);
        return prices.valuation() == Valuation.NPC ? npc : Math.max(npc, prices.bazaarSell(key).orElse(0));
    }

    private double salvage(String key) {
        if (upgrades == null) return 0;
        double value = 0;
        for (var part : upgrades.salvages(key)) {
            if (part.kind() == UpgradeCost.Kind.ESSENCE) value += part.amount() * FishingProfit.price(prices, part.id());
        }
        return value;
    }
}
