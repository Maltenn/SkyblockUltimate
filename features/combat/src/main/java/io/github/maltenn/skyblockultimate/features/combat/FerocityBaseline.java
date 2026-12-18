package io.github.maltenn.skyblockultimate.features.combat;

import java.util.OptionalDouble;

final class FerocityBaseline {
    private final long steadyMillis;
    private double current;
    private long since = -1;
    private OptionalDouble baseline = OptionalDouble.empty();

    FerocityBaseline(long seconds) {
        steadyMillis = seconds * 1000;
    }

    void accept(double value, boolean stacksActive, long now) {
        if (since >= 0 && now - since >= steadyMillis) baseline = OptionalDouble.of(current);
        if (stacksActive) since = -1;
        else if (since < 0 || value != current) since = now;
        current = value;
    }

    long remainingMillis(long now) {
        return since < 0 ? 0 : Math.max(0, since + steadyMillis - now);
    }

    OptionalDouble baseline() { return baseline; }
    double bonus() { return Math.max(0, current - baseline.orElse(current)); }
}
