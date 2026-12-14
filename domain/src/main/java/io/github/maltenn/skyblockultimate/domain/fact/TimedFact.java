package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.Objects;

/** A fact with the client tick it arrived on, as stored in recordings. */
public record TimedFact(long tick, Fact fact) {
    public TimedFact {
        Objects.requireNonNull(fact, "fact");
    }
}
