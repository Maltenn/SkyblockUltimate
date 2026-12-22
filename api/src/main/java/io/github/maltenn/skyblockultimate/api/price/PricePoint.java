package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.time.Instant;

/** Local sample of instant buy and instant sell prices. An unavailable side is NaN. */
@Experimental
public record PricePoint(Instant at, double buy, double sell) {}
