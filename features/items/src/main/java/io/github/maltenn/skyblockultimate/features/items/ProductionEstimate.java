package io.github.maltenn.skyblockultimate.features.items;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** @param storedPerHour items as they are stored, fewer than made behind a compactor */
record ProductionEstimate(double actionsPerHour, double itemsPerHour,
                          OptionalDouble hoursToFull, OptionalDouble coinsPerHour, double storedPerHour) {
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
        return new ProductionEstimate(actions, items, hours, coins, stored);
    }

    /** Minions whose items take each other's place, so a second kind is not one more. Inferno has its own estimate. */
    static final Set<String> INSTEAD = Set.of("Flower Minion", "Fishing Minion", "Mushroom Minion", "Gravel Minion",
            "Inferno Minion");
    /** Fewer items than this say too little about the mix. */
    static final long ENOUGH = 64;

    /**
     * What else lies in the storage for each raw main item in it: a Zombie Minion's carrots, a Diamond
     * Spreading's diamonds. Measured, so no list of chances is needed. Empty until enough is stored.
     *
     * @param raw raw main items in one of an id, empty for anything else
     */
    static Map<String, Double> beside(Map<String, Long> stored, Function<String, OptionalDouble> raw) {
        double main = 0;
        var others = new HashMap<String, Long>();
        for (var entry : stored.entrySet()) {
            var units = raw.apply(entry.getKey());
            if (units.isPresent()) main += units.getAsDouble() * entry.getValue();
            else others.put(entry.getKey(), entry.getValue());
        }
        if (main < ENOUGH) return Map.of();
        double total = main;
        return others.entrySet().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> e.getValue() / total));
    }

    /** The same minion with its second drops: more items, more coins and a storage that fills sooner. */
    ProductionEstimate with(Map<String, Double> beside, Function<String, OptionalDouble> price) {
        if (beside.isEmpty() || itemsPerHour <= 0) return this;
        double more = 0;
        double worth = 0;
        for (var entry : beside.entrySet()) {
            double hourly = itemsPerHour * entry.getValue();
            more += hourly;
            worth += hourly * price.apply(entry.getKey()).orElse(0);
        }
        double coins = worth;
        double slots = more;
        var hours = hoursToFull.isEmpty() || storedPerHour <= 0 ? hoursToFull
                : OptionalDouble.of(hoursToFull.getAsDouble() * storedPerHour / (storedPerHour + slots));
        return new ProductionEstimate(actionsPerHour, itemsPerHour + more, hours,
                coinsPerHour.isEmpty() ? coinsPerHour : OptionalDouble.of(coinsPerHour.getAsDouble() + coins),
                storedPerHour + slots);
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
