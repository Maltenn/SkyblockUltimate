package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.Objects;

/**
 * A fact with the client tick it arrived on, as stored in recordings.
 *
 * @param at the PC's clock in milliseconds, or null: only live captures have it
 */
public record TimedFact(long tick, Fact fact, Long at) {
    public TimedFact {
        Objects.requireNonNull(fact, "fact");
    }

    public TimedFact(long tick, Fact fact) {
        this(tick, fact, null);
    }
}
