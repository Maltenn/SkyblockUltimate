package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

record PoisonCheck(long total, long toxic, long twilight, Optional<Long> arrows, String state,
                   boolean arrowsLow, String level) {
    private static final String TOXIC = "TOXIC_ARROW_POISON";
    private static final String TWILIGHT = "TWILIGHT_ARROW_POISON";
    static final Set<String> IDS = Set.of(TOXIC, TWILIGHT);

    static PoisonCheck check(Map<String, Long> poison, Optional<Long> arrows, long poisonMin, long arrowMin) {
        long total = IDS.stream().mapToLong(id -> poison.getOrDefault(id, 0L)).sum();
        String state = total == 0 ? "missing" : total < poisonMin ? "low" : "ok";
        boolean arrowsLow = arrows.filter(count -> count < arrowMin).isPresent();
        String level = total == 0 ? "danger" : total < poisonMin || arrowsLow ? "warning" : "ok";
        return new PoisonCheck(total, poison.getOrDefault(TOXIC, 0L), poison.getOrDefault(TWILIGHT, 0L),
                arrows, state, arrowsLow, level);
    }
}
