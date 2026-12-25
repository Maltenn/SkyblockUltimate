package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Map;

/**
 * What the player's own Bazaar buy orders will still bring in, by product id: items not filled yet plus filled ones
 * not claimed. From the last look at the order menu and chat since. Absent until the first look.
 */
@Experimental
public record OpenBuyOrders(Map<String, Long> coming, long readAtMillis) {
    public static final ValueKey<OpenBuyOrders> KEY = ValueKey.of("items.bazaar_buying", OpenBuyOrders.class);

    public OpenBuyOrders {
        coming = Map.copyOf(coming);
    }
}
