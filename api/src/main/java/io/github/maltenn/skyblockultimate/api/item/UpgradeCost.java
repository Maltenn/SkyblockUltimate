package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** One ingredient keyed by Bazaar product (ESSENCE_TYPE), SkyBlock item id or {@link #COINS}. */
@Experimental
public record UpgradeCost(Kind kind, String id, int amount) {
    /** The id of a plain coin cost. */
    public static final String COINS = "COINS";

    @Experimental
    public enum Kind { ESSENCE, ITEM, COINS }
}
