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

    private static final Map<String, Kind> KINDS = load();

    /** Shards whose Bazaar product is not their name. Source: Feesh FishingProfitDrops.kt. */
    private static final Map<String, String> SHARDS = Map.of(
            "ABYSSAL_LANTERNFISH", "ABYSSAL_LANTERN", "INKLING", "NIGHT_SQUID", "BOGGED", "SEA_ARCHER",
            "LOCH_EMPEROR", "SEA_EMPEROR", "SEASHINE", "SEA_SHINE", "FLIPFLOPPER", "FLIP_FLOPPER",
            "STRIDERSURFER", "STRIDER_SURFER");

    /** Items whose name in the inventory and the sack message is not the one in the item list. Source: Feesh FishingProfitDrops.kt. */
    private static final Map<String, String> RENAMED = Map.of("clay", "CLAY_BALL", "enchanted clay", "ENCHANTED_CLAY_BLOCK",
            "enchanted jungle wood", "ENCHANTED_JUNGLE_LOG", "wilted rose", "ENDSTONE_ROSE");

    private final Prices prices;
    private final ItemUpgrades upgrades;

    /** @param upgrades null when the item list is not available */
    FishingLoot(Prices prices, ItemUpgrades upgrades) {
        this.prices = prices;
        this.upgrades = upgrades;
    }

    private static Map<String, Kind> load() {
        var stream = FishingLoot.class.getResourceAsStream("/data/fishing/fishing_loot.csv");
        if (stream == null) throw new IllegalStateException("Missing the fishing loot list");
        var kinds = new HashMap<String, Kind>();
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.equals("key,kind")) continue;
                int comma = line.indexOf(',');
                Kind kind = Kind.valueOf(line.substring(comma + 1).toUpperCase(Locale.ROOT));
                if (kinds.put(line.substring(0, comma), kind) != null) throw new IllegalArgumentException(line);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the fishing loot list", e);
        }
        return Map.copyOf(kinds);
    }

    static Optional<Kind> kind(String key) {
        if (TrophyInventory.fillet(key) > 0) return Optional.of(Kind.FISH);
        return Optional.ofNullable(KINDS.get(key));
    }

    /** The price key of a name in chat or in a sack message. */
    Optional<String> id(String name) {
        var trophy = TrophyInventory.id(name);
        if (trophy.isPresent()) return trophy;
        String renamed = RENAMED.get(name.strip().toLowerCase(Locale.ROOT));
        if (renamed != null) return Optional.of(renamed); // "Clay" alone would be the block.
        var known = prices.idForName(name);
        if (known.isPresent()) return known;
        // A stat icon can stand in front of a gemstone.
        int start = 0;
        while (start < name.length() && !Character.isLetterOrDigit(name.codePointAt(start))) {
            start += Character.charCount(name.codePointAt(start));
        }
        String plain = name.substring(start);
        if (start > 0) known = prices.idForName(plain);
        if (known.isPresent()) return known;
        String upper = plain.toUpperCase(Locale.ROOT).replace("'", "").replace('-', '_').replace(' ', '_');
        if (upper.endsWith("_GEMSTONE")) return Optional.of(upper.substring(0, upper.length() - "STONE".length()));
        if (upper.endsWith("_SHARD")) {
            String shard = upper.substring(0, upper.length() - "_SHARD".length());
            String product = "SHARD_" + SHARDS.getOrDefault(shard, shard);
            if (prices.bazaarSell(product).isPresent()) return Optional.of(product);
        }
        return Optional.empty();
    }

    /** What one brings by the best way to turn it into coins, or 0 when that is unknown. */
    double value(String key) {
        int fillet = TrophyInventory.fillet(key);
        double value = KINDS.get(key) == Kind.GEAR ? withoutListings(key) : FishingProfit.price(prices, key);
        if (fillet > 0) value = Math.max(value, fillet * FishingProfit.price(prices, "MAGMA_FISH"));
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
