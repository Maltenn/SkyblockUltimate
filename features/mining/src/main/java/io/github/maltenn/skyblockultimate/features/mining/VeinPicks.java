package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class VeinPicks {
    private VeinPicks() {}

    /**
     * @param chosen the gem the player farms, before everything else, or null
     * @param recent seconds since the player was done at a vein: those come last, the longest ago first
     */
    static List<GemVein> pick(List<GemVein> veins, Vec3 feet, Gem.Type chosen, Set<Gem.Type> wanted,
                              Map<Vec3, Long> recent, double range, int max) {
        return veins.stream().filter(v -> v.distance(feet) <= range)
                .sorted(Comparator.comparing((GemVein v) -> v.gem() != chosen)
                        .thenComparing(v -> !wanted.contains(v.gem()))
                        .thenComparing(v -> recent.containsKey(v.anchor()))
                        .thenComparingLong(v -> -recent.getOrDefault(v.anchor(), 0L))
                        .thenComparingDouble(v -> v.distance(feet))
                        .thenComparingInt(GemVein::minX).thenComparingInt(GemVein::minY)
                        .thenComparingInt(GemVein::minZ).thenComparing(GemVein::gem))
                .limit(max).toList();
    }

    static List<GemVein> perGem(List<GemVein> ranked) {
        Set<Gem.Type> seen = new HashSet<>();
        return ranked.stream().filter(v -> seen.add(v.gem())).toList();
    }
}
