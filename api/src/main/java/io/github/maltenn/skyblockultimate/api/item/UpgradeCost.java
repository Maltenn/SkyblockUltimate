package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** One ingredient keyed by Bazaar product (ESSENCE_TYPE) or SkyBlock item id. */
@Experimental
public record UpgradeCost(Kind kind, String id, int amount) {
    @Experimental
    public enum Kind { ESSENCE, ITEM }
}
