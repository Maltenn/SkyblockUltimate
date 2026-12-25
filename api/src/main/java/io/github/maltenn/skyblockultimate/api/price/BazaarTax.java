package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;

/**
 * What the Bazaar keeps of a sale on this profile. Every feature that shows coins after tax asks here:
 * first the rate the player's own Bazaar menu showed, else {@link #SETTING}, four times as high while a
 * mayor with Quad Taxes rules. Observe {@link #PERCENT} to work a shown figure out again.
 */
@Experimental
public interface BazaarTax {
    /**
     * Hundredths of a percent, used until a Bazaar page shows the player's rate. 0 leaves the tax out
     * everywhere. The name is from the feature that had it first, so saved choices keep working.
     */
    Setting<Long> SETTING = Setting.wholeNumber("items.sell_method.tax_percent", 125, 0, 300);

    /** The rate in percent, for example 1.25. */
    ValueKey<Double> PERCENT = ValueKey.of("prices.bazaar_tax_percent", Double.class);

    /** The part of a sale that is kept, for example 0.0125. */
    double rate();

    /** True when the rate comes from the player's own Bazaar menu instead of the setting. */
    boolean read();

    /** {@link #rate} in whole hundredths of a percent, for example 125. */
    default long points() {
        return Math.round(rate() * 10_000);
    }

    /** {@link #points()} for code that has the values at hand and not this service. */
    static long points(ValueReader values) {
        return values.get(PERCENT).map(percent -> Math.round(percent * 100)).orElse(SETTING.defaultValue());
    }
}
