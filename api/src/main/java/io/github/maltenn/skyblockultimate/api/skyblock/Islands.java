package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Locale;
import java.util.Map;

/**
 * Names for islands. {@link SkyblockValues#ISLAND} holds Hypixel's own mode, such as {@code dynamic}
 * or {@code combat_3}; our data files use readable ids, such as {@code private_island}. Compare
 * through {@link #id} so either spelling works. Feature scopes list both.
 */
@Experimental
public final class Islands {
    // Same pairs as data/datasets/islands. Modes equal to their id need no row.
    private static final Map<String, String> IDS = Map.ofEntries(
            Map.entry("dynamic", "private_island"),
            Map.entry("farming_1", "farming_islands"),
            Map.entry("foraging_1", "the_park"),
            Map.entry("foraging_2", "galatea"),
            Map.entry("foraging_3", "torrhus_canyon"),
            Map.entry("mining_1", "gold_mine"),
            Map.entry("mining_2", "deep_caverns"),
            Map.entry("mining_3", "dwarven_mines"),
            Map.entry("mineshaft", "glacite_mineshafts"),
            Map.entry("combat_1", "spiders_den"),
            Map.entry("combat_3", "the_end"),
            Map.entry("kuudra", "kuudras_hollow"),
            Map.entry("fishing_1", "backwater_bayou"),
            Map.entry("winter", "jerrys_workshop"),
            Map.entry("rift", "the_rift"));

    private Islands() {}

    /** Our id for a Hypixel mode; an id or an unknown mode comes back trimmed and in lower case. */
    public static String id(String mode) {
        String key = mode.strip().toLowerCase(Locale.ROOT);
        return IDS.getOrDefault(key, key);
    }

    /**
     * Whether the player is on their own (or their co-op's) {@code private_island} or {@code garden}. A visit to
     * another player's has the same mode, and its tab list, minions and menus are the owner's.
     */
    public static boolean own(Values values, String id) {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter(id::equals).isPresent()
                && !values.get(SkyblockValues.GUEST).orElse(false);
    }
}
