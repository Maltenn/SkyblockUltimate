package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

final class PhoneCooldown {
    // docs/game/combat-slayers.md, Maddox the Slayer. Pending a live timing.
    private static final long SECONDS = 20;
    private Instant last;

    void called(Instant now) { last = now; }

    Optional<Long> secondsLeft(Instant now) {
        if (last == null) return Optional.empty();
        long elapsed = Math.max(0, Duration.between(last, now).toSeconds());
        return Optional.of(Math.max(0, SECONDS - elapsed));
    }
}
