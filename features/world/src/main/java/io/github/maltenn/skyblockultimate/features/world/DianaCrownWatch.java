package io.github.maltenn.skyblockultimate.features.world;

/** Compare consecutive samples of one worn crown. SBO CrownOfAvarice.kt caps consumption at 1B. */
final class DianaCrownWatch {
    static final long MAX = 1_000_000_000L;
    record Gain(long coins, boolean digit, boolean maxed) {}

    private DianaCrownReading previous;

    void reset() {
        previous = null;
    }

    Gain sample(DianaCrownReading reading) {
        var before = previous;
        previous = reading;
        if (before == null || !before.uuid().equals(reading.uuid()) || before.coins() >= reading.coins())
            return new Gain(0, false, false);
        long count = Math.min(MAX, reading.coins());
        long old = Math.min(MAX, before.coins());
        return new Gain(count - old, count >= nextDigit(old), old < MAX && count == MAX);
    }

    static long nextDigit(long coins) {
        long step = 10;
        while (step <= coins) step *= 10;
        return step;
    }
}
