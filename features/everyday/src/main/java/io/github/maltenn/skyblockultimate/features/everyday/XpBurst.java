package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** One quiet-period window. The caller drains due gains before adding the next one. */
final class XpBurst {
    record Gain(long amount, String reason, OptionalLong progress, OptionalLong needed) {}
    record Source(long xp, int count) {}
    record Burst(long total, Map<String, Source> sources, List<Gain> gains,
                 OptionalLong firstProgress, OptionalLong lastProgress, OptionalLong needed,
                 boolean crossed, OptionalLong level) {}

    private final List<Gain> gains = new ArrayList<>();
    private long first, last, window, minimum;
    private boolean crossed;
    private OptionalLong level = OptionalLong.empty();

    void configure(long seconds, long minXp) {
        window = seconds * 1000;
        minimum = minXp;
    }

    boolean open() {
        return crossed || !gains.isEmpty();
    }

    void add(long gained, String reason, OptionalLong progress, OptionalLong needed, long now) {
        if (!open()) first = now;
        last = now;
        gains.add(new Gain(gained, reason, progress, needed));
    }

    void markLevel(OptionalLong number, long now) {
        // A tab rise may arrive just before its action bar. Leave room for the gain.
        if (!open()) first = last = now;
        crossed = true;
        level = number;
    }

    Optional<Burst> due(long now) {
        if (!open() || (now - last < window && now - first < 20_000)) return Optional.empty();
        return finish();
    }

    Optional<Burst> finish() {
        if (gains.isEmpty() && crossed) {
            var result = new Burst(0, Map.of(), List.of(), OptionalLong.empty(), OptionalLong.empty(),
                    OptionalLong.empty(), true, level);
            clear();
            return Optional.of(result);
        }
        // Include small gains in a qualifying burst, even if they came first.
        if (gains.stream().noneMatch(g -> g.amount() >= minimum)) {
            clear();
            return Optional.empty();
        }
        Map<String, Source> sources = new LinkedHashMap<>();
        long total = 0;
        for (Gain gain : gains) {
            total += gain.amount();
            sources.merge(gain.reason(), new Source(gain.amount(), 1),
                    (a, b) -> new Source(a.xp() + b.xp(), a.count() + b.count()));
        }
        Gain end = gains.getLast();
        var result = new Burst(total, Collections.unmodifiableMap(sources), List.copyOf(gains),
                gains.getFirst().progress(), end.progress(), end.needed(), crossed, level);
        clear();
        return Optional.of(result);
    }

    void clear() {
        gains.clear();
        crossed = false;
        level = OptionalLong.empty();
    }
}
