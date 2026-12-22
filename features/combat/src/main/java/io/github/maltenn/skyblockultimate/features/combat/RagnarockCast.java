package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;

/**
 * Deadlines use the original cast time, even if a scheduler tick arrives late. Once the action bar
 * shows this cast, its own words set the edges and the timer is only a late fallback.
 */
final class RagnarockCast {
    enum Phase { IDLE, CHANNEL, ACTIVE, CANCELLED }
    enum Kind { ACTIVE_STARTED, CANCELLED, ENDED }
    record Change(Kind kind) {}

    private Phase phase = Phase.IDLE;
    private long channelMillis, buffMillis, graceMillis;
    private long start, phaseStart, lastUpdate;
    private long casts, successes, cancels;
    private long strength = -1;
    /** The bar showed the channel of this cast; the bar gave its active edge. */
    private boolean barSeen, exact;
    private static final long BAR_LAG = 1000;
    private long previousStrength = -1;

    void configure(long channelMillis, long buffMillis, long graceMillis) {
        this.channelMillis = channelMillis;
        this.buffMillis = buffMillis;
        this.graceMillis = graceMillis;
    }

    List<Change> cast(long now, long gain) {
        if (phase == Phase.CHANNEL) return List.of();
        boolean replacing = phase == Phase.ACTIVE;
        previousStrength = strength;
        strength = gain;
        casts++;
        start = phaseStart = lastUpdate = now;
        phase = Phase.CHANNEL;
        barSeen = exact = false;
        return replacing ? List.of(new Change(Kind.ENDED)) : List.of();
    }

    /** The bar counts the channel down. Returns false when no cast is running yet. */
    boolean channelling() {
        if (phase != Phase.CHANNEL) return false;
        barSeen = true;
        return true;
    }

    /** The bar says the channel completed: the buff runs from now, not from the timer's guess. */
    List<Change> completed(long now) {
        if (now < lastUpdate) return List.of();
        if (phase == Phase.ACTIVE && !exact && now - phaseStart <= 2 * BAR_LAG) {
            phaseStart = lastUpdate = now;
            exact = true;
            return List.of();
        }
        if (phase != Phase.CHANNEL) return List.of();
        phase = Phase.ACTIVE;
        phaseStart = lastUpdate = now;
        barSeen = exact = true;
        successes++;
        return List.of(new Change(Kind.ACTIVE_STARTED));
    }

    private long channel() {
        return channelMillis + graceMillis + (barSeen ? BAR_LAG : 0);
    }

    boolean exact() { return exact; }

    List<Change> cancelled(long now) {
        if (now < lastUpdate) return List.of();
        if (phase == Phase.ACTIVE && now - phaseStart <= graceMillis) {
            successes--;
        } else if (phase != Phase.CHANNEL || now - start > channel() + graceMillis) {
            return List.of();
        }
        phase = Phase.CANCELLED;
        phaseStart = lastUpdate = now;
        strength = previousStrength;
        cancels++;
        return List.of(new Change(Kind.CANCELLED));
    }

    List<Change> advance(long now) {
        if (now < lastUpdate) return List.of();
        lastUpdate = now;
        boolean started = phase == Phase.CHANNEL && now - start >= channel();
        if (started) {
            phaseStart = start + channel();
            phase = Phase.ACTIVE;
            successes++;
        }
        if (phase == Phase.ACTIVE && now - phaseStart >= buffMillis) {
            phase = Phase.IDLE;
            return started ? List.of(new Change(Kind.ACTIVE_STARTED), new Change(Kind.ENDED))
                    : List.of(new Change(Kind.ENDED));
        }
        if (phase == Phase.CANCELLED && now - phaseStart >= 5000) phase = Phase.IDLE;
        return started ? List.of(new Change(Kind.ACTIVE_STARTED)) : List.of();
    }

    private long duration() {
        return switch (phase) {
            case CHANNEL -> barSeen ? channelMillis : channelMillis + graceMillis;
            case ACTIVE -> buffMillis;
            case CANCELLED -> 5000;
            case IDLE -> 0;
        };
    }

    float progress(long now) {
        return phase == Phase.IDLE ? 0 : Math.clamp((float) (now - phaseStart) / duration(), 0f, 1f);
    }

    long secondsLeft(long now) {
        return Math.max(0, duration() - Math.max(0, now - phaseStart) + 999) / 1000;
    }

    double afterSeconds() { return (phaseStart - start) / 1000.0; }
    Phase phase() { return phase; }
    long castStartMillis() { return start; }
    long strength() { return strength; }
    void updateGain(long gain) { strength = gain; }
    long casts() { return casts; }
    long successes() { return successes; }
    long cancels() { return cancels; }

    void clear() {
        phase = Phase.IDLE;
        barSeen = exact = false;
        start = phaseStart = lastUpdate = casts = successes = cancels = 0;
        strength = previousStrength = -1;
    }
}
