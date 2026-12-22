package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;

/** Immutable facts for one election. A missing haul is different from a zero-coin haul. */
record DianaEvent(int year, boolean running, long burrows, long millis, long creatures,
                  long inquisitors, long sphinxes, long manticores, long kings,
                  OptionalLong today, long unpriced, Optional<Worth> then, List<DianaLootBook.Row> items) {
    record Worth(long profit, Valuation valuation, long unpriced) {}

    OptionalLong profit(boolean historical) {
        return historical && then.isPresent() ? OptionalLong.of(then.get().profit()) : today;
    }

    OptionalLong perHour() { return perHour(false); }
    OptionalLong perBurrow() { return perBurrow(false); }

    OptionalLong perHour(boolean historical) {
        var amount = profit(historical);
        return millis < 60_000 || amount.isEmpty() ? OptionalLong.empty()
                : OptionalLong.of(Math.round(amount.getAsLong() * 3_600_000.0 / millis));
    }

    OptionalLong perBurrow(boolean historical) {
        var amount = profit(historical);
        return burrows == 0 || amount.isEmpty() ? OptionalLong.empty()
                : OptionalLong.of(Math.round((double) amount.getAsLong() / burrows));
    }

    OptionalLong metric(String metric, boolean historical) {
        if (today.isEmpty()) return OptionalLong.empty();
        return switch (metric) {
            case "rate" -> perHour(historical);
            case "burrow" -> perBurrow(historical);
            case "creatures" -> OptionalLong.of(creatures);
            default -> profit(historical);
        };
    }
}
