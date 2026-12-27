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
        if (known(source, species, count, now)) return false;
        Told before = told.get(species);
        told.put(species, new Told(source, now, count + (recent(before, now) && before.source == source ? before.left : 0)));
        return true;
    }

    /** Whether the other source just told about the same creature. This one is not remembered as told. */
    boolean known(Source source, String species, int count, Instant now) {
        Told before = told.get(species);
        if (!recent(before, now) || before.source == source || before.left == 0) return false;
        before.left -= Math.min(before.left, count);
        return true;
    }

    private static boolean recent(Told before, Instant now) {
        return before != null && !now.isBefore(before.at) && now.isBefore(before.at.plus(WINDOW));
    }
}
