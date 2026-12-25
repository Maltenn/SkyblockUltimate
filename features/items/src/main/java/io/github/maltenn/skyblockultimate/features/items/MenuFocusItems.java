package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Single items a menu refuses, and what the salvage menu takes, from SkyHanni-REPO (MIT). By SkyBlock id, which a
 * reforge, a star, a Recombobulator or a new display name leaves alone. Items are missing.
 */
final class MenuFocusItems {
    private static final Map<String, Set<String>> LISTS = new HashMap<>();

    static {
        var stream = MenuFocusItems.class.getResourceAsStream("/data/items/menu_focus.tsv");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                LISTS.computeIfAbsent(f[0], menu -> new HashSet<>()).add(f[1]);
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static final Set<String> NOT_STORED = LISTS.get("storage");
    static final Set<String> NOT_TRADED = LISTS.get("trade");
    static final Set<String> NOT_AUCTIONED = LISTS.get("auction");
    static final Set<String> SALVAGED = LISTS.get("salvage");
    /** What a Composter takes, and everything crafted from it. */
    static final Set<String> COMPOSTED = LISTS.get("composter");

    /** One id for many different things. The item list refuses all of them at once, so for these it proves nothing. */
    private static final Set<String> MANY_THINGS = Set.of("ENCHANTED_BOOK", "ATTRIBUTE_SHARD");

    private MenuFocusItems() {}

    /**
     * What Hypixel's item list says about auctions, empty when it says nothing we can trust.
     *
     * @param list null without an item list
     */
    static Optional<Boolean> auctionable(ItemUpgrades list, String id) {
        return list == null || MANY_THINGS.contains(id) ? Optional.empty() : list.auctionable(id);
    }
}
