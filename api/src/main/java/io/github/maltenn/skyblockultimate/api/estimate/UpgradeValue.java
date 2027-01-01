package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Resale share per copy and number of installed parts with no quote. Safe to save without item data. */
@Experimental
public record UpgradeValue(double coins, int missing) {
    public static final UpgradeValue NONE = new UpgradeValue(0, 0);

    public UpgradeValue {
        if (!Double.isFinite(coins) || coins < 0 || missing < 0) throw new IllegalArgumentException();
    }
}
