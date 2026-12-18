package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Optional;

/** One locked boss. Only entity reads count towards confirmation of a tag change. */
final class BoomPhase {
    enum State { NONE, CHARGING }
    sealed interface Event permits Started, Ended {}
    record Started(long index, double gap) implements Event {}
    record Ended(double lasted, boolean measured) implements Event {}

    private State state = State.NONE;
    private long anchor = -1, count;
    private long firstMiss = -1, lost = -1;
    private boolean seen, complete;

    Optional<Event> read(long now, boolean tag) {
        if (anchor < 0) anchor = now;
        lost = -1;
        boolean previous = seen;
        seen = true;
        if (state == State.NONE) {
            if (!tag) return Optional.empty();
            state = State.CHARGING;
            complete = previous;
            double gap = (now - anchor) / 1000.0;
            anchor = now;
            return Optional.of(new Started(++count, gap));
        }
        if (tag) firstMiss = -1;
        else if (firstMiss < 0) firstMiss = now;
        else return end(now, complete);
        return Optional.empty();
    }

    void missing(long now) {
        if (lost < 0) lost = now;
        seen = complete = false;
        firstMiss = -1;
    }

    boolean expired(long now) {
        return lost >= 0 && now - lost >= 2000;
    }

    double left(long now, double length) {
        return Math.max(0, length - (now - anchor) / 1000.0);
    }

    Optional<Event> gone(long now) {
        return end(now, false);
    }

    private Optional<Event> end(long now, boolean observed) {
        if (state == State.NONE) return Optional.empty();
        double lasted = ((firstMiss >= 0 ? firstMiss : lost >= 0 ? lost : now) - anchor) / 1000.0;
        state = State.NONE;
        firstMiss = -1;
        return Optional.of(new Ended(lasted, observed && BoomTiming.valid(lasted)));
    }
}
