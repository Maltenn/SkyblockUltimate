package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.time.Instant;
import java.util.List;

/**
 * Up to 30 levels per side, highest bid and lowest offer first. We interpret sellMovingWeek
 * as instant sells and buyMovingWeek as instant buys. Their exact meaning needs a live check.
 */
@Experimental
public record BazaarBook(List<Level> buyOrders, List<Level> sellOffers, long instantSellsWeek,
                         long instantBuysWeek, Instant fetched) {
    public BazaarBook {
        buyOrders = List.copyOf(buyOrders);
        sellOffers = List.copyOf(sellOffers);
    }

    @Experimental
    public record Level(double pricePerUnit, long amount, int orders) {
        public Level {
            if (!Double.isFinite(pricePerUnit) || pricePerUnit <= 0 || amount <= 0 || orders <= 0)
                throw new IllegalArgumentException("Invalid Bazaar level");
        }
    }
}
