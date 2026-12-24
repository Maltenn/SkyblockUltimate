package io.github.maltenn.skyblockultimate.core.terrain;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Optional;
import java.util.Set;

/**
 * Where remembered ground belongs, so that no island shows another one's.
 *
 * @param id our island id, with {@code alpha-} in front on the Alpha network
 * @param fixed every lobby of this island has the same map, so it can be kept after leaving
 */
public record TerrainPlace(String id, boolean fixed) {
    private static final Set<String> FIXED = Set.of(
            "hub", "farming_islands", "the_park", "galatea", "torrhus_canyon", "gold_mine", "deep_caverns",
            "dwarven_mines", "spiders_den", "the_end", "crimson_isle", "backwater_bayou", "dungeon_hub",
            "jerrys_workshop", "the_rift");
    /** Doors, walls and rooms change during a run, and the server sends all that is near anyway. */
    private static final Set<String> NEVER = Set.of("dungeon", "kuudras_hollow", "glacite_mineshafts", "limbo");

    /** Player islands, gardens, the Crystal Hollows and any place we do not know last for one visit only. */
    public static Optional<TerrainPlace> of(String mode, boolean alpha) {
        String id = Islands.id(mode).replaceAll("[^a-z0-9_]", "_");
        if (id.isEmpty() || NEVER.contains(id)) return Optional.empty();
        return Optional.of(new TerrainPlace(alpha ? "alpha-" + id : id, FIXED.contains(id)));
    }
}
