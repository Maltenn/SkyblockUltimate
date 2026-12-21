package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Optional;

final class PrecisionUptime {
    private long live, aimed;

    void sample(long millis, boolean onTarget) {
        live += millis;
        if (onTarget) aimed += millis;
    }

    Optional<Long> percent() {
        return live < 1000 ? Optional.empty() : Optional.of(Math.round(100.0 * aimed / live));
    }

    void reset() {
        live = aimed = 0;
    }
}
