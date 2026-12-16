package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Instant;

/** One pending announcement per active profile. The inline and separate signals never stack. */
final class SpeciesCounter {
    private Instant pending;

    void arm(Instant now) {
        pending = now;
    }

    void cancel() {
        pending = null;
    }

    int count(Instant now, boolean inline, boolean countDouble) {
        boolean paired = pending != null && !now.isBefore(pending) && !now.isAfter(pending.plusSeconds(1));
        cancel();
        return countDouble && (inline || paired) ? 2 : 1;
    }
}
