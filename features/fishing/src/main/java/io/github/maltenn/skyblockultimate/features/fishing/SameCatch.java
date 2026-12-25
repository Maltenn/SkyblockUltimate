package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** One creature of a friend can be news twice: the party line, and its body coming into view. */
final class SameCatch {
    enum Source { PARTY, SIGHT }

    private static final AcrossWarps<SameCatch> SHARED = new AcrossWarps<>(SameCatch::new);
    private static final Duration WINDOW = Duration.ofSeconds(10);

    private static final class Told {
        final Source source;
        final Instant at;
        int left;

        Told(Source source, Instant at, int left) {
            this.source = source;
            this.at = at;
            this.left = left;
        }
    }
    private final Map<String, Told> told = new HashMap<>();

    static SameCatch of(Values values) {
        return SHARED.of(values);
    }

    /** Whether this is news. False when the other source just told about the same creature. */
    boolean news(Source source, String species, int count, Instant now) {
        Told before = told.get(species);
        boolean recent = before != null && !now.isBefore(before.at) && now.isBefore(before.at.plus(WINDOW));
        if (recent && before.source != source && before.left > 0) {
            before.left -= Math.min(before.left, count);
            return false;
        }
        told.put(species, new Told(source, now, count + (recent && before.source == source ? before.left : 0)));
        return true;
    }
}
