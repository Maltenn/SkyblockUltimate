package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.OptionalDouble;

/**
 * What a filled crown is worth over an empty one. A crown that reaches 1B becomes its own item: the
 * item lists of NotEnoughUpdates-REPO and Skysoft both hold {@code CROWN_OF_AVARICE_CELEBRATION} with
 * 1,000,000,000 coins consumed and the changed perk, and {@code CROWN_OF_AVARICE} empty. So both ends
 * have an auction price of their own, and nothing has to be guessed from mixed listings.
 */
record CrownWorth(double empty, double full) {
    static final CrownWorth UNKNOWN = new CrownWorth(0, 0);

    static CrownWorth read(Prices prices) {
        // Crowns are sold to players: without the market there is no profit.
        if (prices.valuation() == Valuation.NPC) return UNKNOWN;
        double empty = typical(prices, "CROWN_OF_AVARICE").orElse(0);
        double full = typical(prices, "CROWN_OF_AVARICE_CELEBRATION").orElse(0);
        return empty > 0 && full > empty ? new CrownWorth(empty, full) : UNKNOWN;
    }

    /** One overpriced listing must not set the price of a crown that sells a few times a week. */
    private static OptionalDouble typical(Prices prices, String id) {
        var usual = prices.averageBin(id, 3);
        var now = prices.lowestBin(id);
        if (usual.isEmpty() || now.isEmpty()) return usual.isEmpty() ? now : usual;
        return OptionalDouble.of(Math.min(usual.getAsDouble(), now.getAsDouble()));
    }

    /** The part of the difference that these coins earned, before the auction fee; 0 when unknown. */
    long profit(long coins) {
        return Math.round((full - empty) * coins / DianaCrownWatch.MAX);
    }
}
