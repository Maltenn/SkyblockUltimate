package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class VeinPicks {
    private VeinPicks() {}

    static List<GemVein> pick(List<GemVein> veins, Vec3 feet, Set<Gem.Type> wanted,
                              Set<Vec3> recent, double range, int max) {
        return veins.stream().filter(v -> v.distance(feet) <= range)
                .sorted(Comparator.comparing((GemVein v) -> !wanted.contains(v.gem()))
                        .thenComparing(v -> recent.contains(v.anchor()))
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
