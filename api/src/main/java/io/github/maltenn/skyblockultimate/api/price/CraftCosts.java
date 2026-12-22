package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.Map;
import java.util.Optional;

/** Shared client-thread route planner. All costs are per output item. */
@Experimental
public interface CraftCosts {
    Setting<String> BUY = Setting.choice("items.craft_cost.buy", "instant", "instant", "order");
    Setting<Long> DEPTH = Setting.wholeNumber("items.craft_cost.depth", 6, 1, 10);
    Setting<Boolean> FORGE = Setting.toggle("items.craft_cost.forge", true);

    /** Cheapest acquisition, including direct purchases. */
    Optional<CraftQuote> quote(String priceKey);
    /** Best complete recipe even when buying the finished item costs less. */
    Optional<CraftQuote> production(String priceKey);
    Optional<CraftQuote> direct(String priceKey);
    /** Shopping list for quote, rounding up whole batches. Empty if unpriceable. */
    Map<String, Long> rawMaterials(String priceKey, long count);
    long version();
}
