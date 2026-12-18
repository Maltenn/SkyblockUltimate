package io.github.maltenn.skyblockultimate.features.mining;

import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;

final class NucleusRunClock {
    private Instant start;
    private Instant waitingSince;
    private Instant lastHeader;

    void activity(Instant now) {
        if (start == null) start = now;
    }

    OptionalLong loot(Instant now) {
        lastHeader = now;
        claimed();
        Instant first = start;
        start = null;
        if (first == null || now.isBefore(first) || now.isAfter(first.plusSeconds(7200))) return OptionalLong.empty();
        return OptionalLong.of(Duration.between(first, now).toSeconds());
    }

    void bundle(Instant now) {
        if (lastHeader == null || now.isAfter(lastHeader.plusSeconds(5))) waitingSince = now;
    }

    void claimed() { waitingSince = null; }

    boolean waiting(Instant now) {
        return waitingSince != null && now.isAfter(waitingSince.plusSeconds(5));
    }
}
