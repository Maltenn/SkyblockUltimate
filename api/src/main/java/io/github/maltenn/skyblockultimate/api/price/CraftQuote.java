package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Experimental
public record CraftQuote(String key, double unitCost, Route route, Optional<String> recipeId,
                         List<Part> parts, boolean rough, Optional<Duration> time, Optional<String> requirement) {
    public CraftQuote { parts = List.copyOf(parts); }

    @Experimental
    public enum Route { INSTANT_BUY, BUY_ORDER, AUCTION, NPC_SHOP, CRAFT }

    /** Count per output, possibly fractional for a multi-output batch. */
    @Experimental
    public record Part(String key, double count, Route route, double unitCost) {}
}
