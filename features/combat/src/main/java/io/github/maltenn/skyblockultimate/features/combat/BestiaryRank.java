package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class BestiaryRank {
    private BestiaryRank() {}

    static List<Family> sorted(Collection<Family> all, String order, Map<String, Double> rates, boolean hideLocked) {
        Comparator<Family> metric = switch (order) {
            case "max" -> Comparator.comparingLong(f -> f.leftToMax().orElse(Long.MAX_VALUE));
            case "share" -> Comparator.comparingDouble(f -> -f.nextShare().orElse(-1));
            case "time" -> Comparator.comparingDouble(f -> rates.containsKey(f.key()) && f.leftToNext().isPresent()
                    ? f.leftToNext().getAsLong() / rates.get(f.key()) : Double.POSITIVE_INFINITY);
            default -> Comparator.comparingLong(f -> f.leftToNext().orElse(Long.MAX_VALUE));
        };
        return all.stream().filter(f -> !f.complete() && !(hideLocked && f.locked()))
                .sorted(Comparator.comparing(Family::locked).thenComparing(metric).thenComparing(Family::name))
                .toList();
    }
}
