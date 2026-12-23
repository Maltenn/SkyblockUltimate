package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;

/** Sampled once per client tick. Only the warning latch survives a break in measurements. */
final class Breath {
    static final class Dive {
        private boolean warned;
    }

    private final Dive dive;
    private final int[] history = new int[120];
    private int cursor, samples, flat, previous, maximum;
    private long life, seconds;
    private boolean low, fromFull;

    Breath(Dive dive) {
        this.dive = dive;
    }

    long seconds() { return seconds; }
    boolean low() { return low; }

    void reset() {
        samples = flat = cursor = 0;
        seconds = 0;
        low = false;
        fromFull = false;
    }

    /** Returns true only on a fresh crossing, never just because a setting or world changed. */
    boolean sample(PlayerVitals player, long threshold) {
        if (player == null || player.health() <= 0 || player.maxAir() <= 0) {
            reset();
            return false;
        }
        int air = player.air();
        if (life != player.life() || maximum != player.maxAir()) {
            reset();
            life = player.life();
            maximum = player.maxAir();
        }
        if (air * 5L >= maximum * 4L && (samples == 0 || air > previous || !player.underwater())) {
            dive.warned = false;
        }
        if (!player.underwater() || player.airProtected() || air == 0 || air == maximum) {
            reset();
            fromFull = air == maximum && !player.airProtected();
            previous = air;
            return false;
        }
        if (air > previous) reset();
        boolean falling = samples > 0 && air < previous;
        if (falling) flat = 0;
        else if (++flat >= 40) reset();

        // Use up to six seconds, including skipped Respiration ticks. Refill never counts as slow drain.
        int start = history[samples == history.length ? cursor : 0];
        int elapsed = samples;
        history[cursor] = air;
        cursor = (cursor + 1) % history.length;
        if (samples < history.length) samples++;
        previous = air;
        boolean previouslySafe = seconds == 0 || seconds > threshold;
        if (falling && elapsed >= 10) {
            double ticksPerUnit = (double) elapsed / (start - air);
            // A 15s warning on a vanilla dive can already be due at the first estimate.
            // A low first reading after joining a world must never sound like a fresh dive.
            if (seconds == 0 && start * ticksPerUnit <= threshold * 20
                    && !(fromFull && start == maximum - 1)) dive.warned = true;
            seconds = (long) Math.ceil(air * ticksPerUnit / 20);
        }
        boolean wasLow = low;
        low = seconds > 0 && seconds <= threshold;
        if (!low || wasLow || dive.warned) return false;
        dive.warned = true;
        return falling && previouslySafe;
    }
}
