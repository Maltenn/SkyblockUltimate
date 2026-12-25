package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class ShardIds {
    private ShardIds() {}

    /** Every shard name comes back with each repaint. More names than there are shards, so it never fills in play. */
    private static final int KNOWN = 1024;
    private static final Map<String, String> IDS = new ConcurrentHashMap<>();

    static String productId(String name) {
        String known = IDS.get(name);
        if (known != null) return known;
        String id = ProductNames.shard(name);
        if (IDS.size() < KNOWN) IDS.put(name, id);
        return id;
    }

    /** The id a save made before 2026-12-24 has for this name: seven shards, such as Bogged, went by their name then. */
    static String formerId(String name) {
        return "SHARD_" + name.strip().toUpperCase(Locale.ROOT).replaceAll("['’-]", "").replaceAll(" +", "_");
    }

    /** Whether a save may hold this shard under this id. */
    static boolean saved(String id, String name) {
        return id.equals(productId(name)) || id.equals(formerId(name));
    }
}
