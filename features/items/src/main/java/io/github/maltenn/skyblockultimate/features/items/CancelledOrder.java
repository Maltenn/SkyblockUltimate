package io.github.maltenn.skyblockultimate.features.items;

import java.util.OptionalDouble;

record CancelledOrder(boolean buy, String product, String id, long amount, OptionalDouble price, long at) {
    String side() {
        return buy ? "buy" : "sell";
    }

    boolean beaten(OptionalDouble market) {
        if (market.isEmpty() || price.isEmpty()) return false;
        return buy ? market.getAsDouble() > price.getAsDouble() : market.getAsDouble() < price.getAsDouble();
    }
}
