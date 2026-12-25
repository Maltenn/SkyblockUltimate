package io.github.maltenn.skyblockultimate.features.items;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * What the next faster tier of a minion costs and brings in. Many tiers only add storage, so it may be two up. All
 * materials count at their price, also those the player holds, because they could be sold instead.
 *
 * @param tier the next faster tier, or just the next when none is faster
 * @param cost coins for every tier up to it
 * @param perDay extra coins a day, 0 for a tier that only adds storage
 * @param now the current tier
 * @param another days until one more minion of the current tier has paid for itself, empty without an empty slot
 */
record MinionPayback(int tier, double cost, double perDay, int now, OptionalDouble another) {
    /** Empty when it never pays for itself. */
    OptionalDouble days() {
        return perDay > 0 ? OptionalDouble.of(cost / perDay) : OptionalDouble.empty();
    }

    /**
     * @param coinsPerHour what the minion earns now, without a mayor's bonus
     * @param fresh what one more minion of this tier would earn an hour without fuel or upgrades, empty when no slot is
     *              free for it
     * @return null when the tier does not exist or a price is missing
     */
    static MinionPayback of(MinionTable.Minion minion, int tier, double coinsPerHour, OptionalDouble fresh,
                            MinionUpgrades upgrades) {
        if (tier < 1 || tier >= minion.tiers() || coinsPerHour <= 0) return null;
        int next = tier + 1;
        while (next < minion.tiers() && minion.seconds()[next - 1] >= minion.seconds()[tier - 1]) next++;
        if (minion.seconds()[next - 1] >= minion.seconds()[tier - 1]) next = tier + 1;
        double cost = 0;
        for (int i = tier + 1; i <= next; i++) {
            double step = upgrades.upgrade(minion.name(), i).flatMap(u -> box(u.coins())).orElse(0.0);
            if (step <= 0) return null;
            cost += step;
        }
        // Fuel and other boosts divide the time of both tiers alike, so the plain times give the right share.
        double gain = minion.seconds()[tier - 1] / minion.seconds()[next - 1] - 1;
        return new MinionPayback(next, cost, 24 * coinsPerHour * gain, tier,
                fresh.orElse(0) > 0 ? another(minion, tier, fresh.getAsDouble(), upgrades) : OptionalDouble.empty());
    }

    private static OptionalDouble another(MinionTable.Minion minion, int tier, double coinsPerHour,
                                          MinionUpgrades upgrades) {
        double total = 0;
        for (int i = 1; i <= tier; i++) {
            var cost = upgrades.upgrade(minion.name(), i).flatMap(u -> box(u.coins()));
            // The first tier asks for a wooden tool and a few raw items. A missing price there changes nothing.
            if (cost.isEmpty() && (i > 1 || tier == 1)) return OptionalDouble.empty();
            total += cost.orElse(0.0);
        }
        return total > 0 ? OptionalDouble.of(total / (24 * coinsPerHour)) : OptionalDouble.empty();
    }

    private static Optional<Double> box(OptionalDouble value) {
        return value.isPresent() ? Optional.of(value.getAsDouble()) : Optional.empty();
    }
}
