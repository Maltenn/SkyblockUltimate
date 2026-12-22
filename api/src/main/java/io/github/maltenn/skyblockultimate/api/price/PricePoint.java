package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.time.Instant;

/**
 * Local sample of instant buy and instant sell prices. An unavailable side is NaN.
 *
 * @param boughtWeek units bought instantly in the seven days before the sample, NaN when unknown
 * @param soldWeek units sold instantly in the seven days before the sample, NaN when unknown
 */
@Experimental
public record PricePoint(Instant at, double buy, double sell, double boughtWeek, double soldWeek) {
    public PricePoint(Instant at, double buy, double sell) {
        this(at, buy, sell, Double.NaN, Double.NaN);
    }
}
