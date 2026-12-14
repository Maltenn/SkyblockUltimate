package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.OptionalDouble;

/**
 * Damage per second on one mob from its shown health over a short window. Health that goes up
 * (healing, a new phase) starts the window again, as does another mob.
 */
final class DamageRate {
    static final Duration WINDOW = Duration.ofSeconds(5);
    /** Less than this much time in the window gives no rate yet. */
    static final Duration MIN_SPAN = Duration.ofMillis(1500);

    private record Sample(Instant at, long health) {
    }

    private final Deque<Sample> samples = new ArrayDeque<>();
    private int mob = Integer.MIN_VALUE;

    void reset() {
        samples.clear();
        mob = Integer.MIN_VALUE;
    }

    void sample(int mobId, Instant at, long health) {
        if (mobId != mob || (!samples.isEmpty() && health > samples.peekLast().health())) {
            samples.clear();
            mob = mobId;
        }
        if (samples.isEmpty() || samples.peekLast().health() != health) {
            samples.addLast(new Sample(at, health));
        }
        while (samples.size() > 2 && Duration.between(samples.peekFirst().at(), at).compareTo(WINDOW) > 0) {
            samples.removeFirst();
        }
    }

    OptionalDouble perSecond(Instant now) {
        if (samples.size() < 2) {
            return OptionalDouble.empty();
        }
        Sample first = samples.peekFirst();
        Duration span = Duration.between(first.at(), now);
        if (span.compareTo(MIN_SPAN) < 0) {
            return OptionalDouble.empty();
        }
        double damage = first.health() - samples.peekLast().health();
        return damage <= 0 ? OptionalDouble.empty() : OptionalDouble.of(damage / (span.toMillis() / 1000.0));
    }
}
