package io.github.maltenn.skyblockultimate.features.items;

import java.util.OptionalDouble;
import java.util.function.Function;

record ProductionEstimate(double actionsPerHour, double itemsPerHour,
                          OptionalDouble hoursToFull, OptionalDouble coinsPerHour) {
    static ProductionEstimate of(MinionStorageReading reading, double itemsPerAction, boolean turbo) {
        return of(reading, itemsPerAction, turbo, ignored -> OptionalDouble.empty());
    }

    static ProductionEstimate of(MinionStorageReading reading, double itemsPerAction, boolean turbo,
                                 Function<String, OptionalDouble> price) {
        double seconds = reading.actionSeconds().orElse(0);
        double actions = seconds > 0 ? 3600 / (2 * seconds) : 0;
        double items = actions * itemsPerAction * (turbo ? 2 : 1);
        var hours = reading.capacity().isPresent() && items > 0
                ? OptionalDouble.of(Math.max(0, reading.capacity().getAsLong() - reading.storedTotal()) / items)
                : OptionalDouble.empty();
        var unit = reading.mainItem().map(price).orElse(OptionalDouble.empty());
        var coins = items > 0 && unit.isPresent() ? OptionalDouble.of(items * unit.getAsDouble())
                : OptionalDouble.empty();
        return new ProductionEstimate(actions, items, hours, coins);
    }

    long minutes() {
        return (long) Math.ceil(hoursToFull.orElseThrow() * 60);
    }
}
