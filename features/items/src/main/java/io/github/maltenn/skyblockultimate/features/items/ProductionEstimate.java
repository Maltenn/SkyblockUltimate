package io.github.maltenn.skyblockultimate.features.items;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

record ProductionEstimate(double actionsPerHour, double itemsPerHour,
                          OptionalDouble hoursToFull, OptionalDouble coinsPerHour) {
    static ProductionEstimate of(MinionStorageReading reading, double itemsPerAction, boolean turbo) {
        return of(reading, itemsPerAction, turbo, ignored -> OptionalDouble.empty());
    }

    static ProductionEstimate of(MinionStorageReading reading, double itemsPerAction, boolean turbo,
                                 Function<String, OptionalDouble> price) {
        return of(reading, itemsPerAction, turbo, price, reading.mainItem(), 1);
    }

    /** @param units raw items in one stored item, above 1 behind a compactor */
    static ProductionEstimate of(MinionStorageReading reading, double itemsPerAction, boolean turbo,
                                 Function<String, OptionalDouble> price, Optional<String> item, double units) {
        double seconds = reading.actionSeconds().orElse(0);
        double actions = seconds > 0 ? 3600 / (2 * seconds) : 0;
        double items = actions * itemsPerAction * (turbo ? 2 : 1);
        double stored = items / units;
        var hours = reading.capacity().isPresent() && items > 0
                ? OptionalDouble.of(Math.max(0, reading.capacity().getAsLong() - reading.storedTotal()) / stored)
                : OptionalDouble.empty();
        var unit = item.map(price).orElse(OptionalDouble.empty());
        var coins = items > 0 && unit.isPresent() ? OptionalDouble.of(stored * unit.getAsDouble())
                : OptionalDouble.empty();
        return new ProductionEstimate(actions, items, hours, coins);
    }

    /**
     * Items one action drops: the average of the vanilla block's own drop, 1 for the rest.
     * Source: Minecraft 1.8 block drops; the server's own yield is UNVERIFIED.
     */
    static double yield(String product) {
        return switch (product) {
            case "CLAY_BALL", "SNOW_BALL" -> 4;
            case "GLOWSTONE_DUST", "NETHER_STALK" -> 3;
            case "REDSTONE" -> 4.5;
            case "INK_SACK:4" -> 6;
            case "MELON" -> 5;
            default -> 1;
        };
    }

    long minutes() {
        return (long) Math.ceil(hoursToFull.orElseThrow() * 60);
    }
}
