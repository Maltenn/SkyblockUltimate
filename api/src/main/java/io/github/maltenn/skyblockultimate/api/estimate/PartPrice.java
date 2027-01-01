package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.OptionalDouble;

/**
 * What replacing one part costs today: the Bazaar's instant buy, else its instant sell, else the
 * lowest BIN, else the typical lowest BIN of the last day or three.
 *
 * @param substitute which stand-in was used, or empty for the ordinary price
 */
@Experimental
public record PartPrice(OptionalDouble coins, String substitute) {
    public static final PartPrice NONE = new PartPrice(OptionalDouble.empty(), "");

    public static PartPrice of(String id, Prices prices) {
        if (id.isEmpty()) return NONE;
        var price = prices.bazaarBuy(id);
        if (known(price)) return new PartPrice(price, "");
        price = prices.bazaarSell(id);
        if (known(price)) return new PartPrice(price, "insta-sell");
        price = prices.lowestBin(id);
        if (known(price)) return new PartPrice(price, "");
        for (int days : new int[] {1, 3}) {
            price = prices.averageBin(id, days);
            if (known(price)) return new PartPrice(price, days + " day average");
        }
        return NONE;
    }

    private static boolean known(OptionalDouble price) {
        return price.isPresent() && price.getAsDouble() > 0;
    }
}
