package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/**
 * Keys of the core SkyBlock values, readable through {@code Values} by features, custom HUD
 * widgets and rules. Each is present only while the player is on SkyBlock and the game shows it.
 */
@Experimental
public final class SkyblockValues {
    /** Coins in the purse, whole coins. */
    public static final ValueKey<Long> PURSE = ValueKey.of("skyblock.purse", Long.class);
    /** Bits available. */
    public static final ValueKey<Long> BITS = ValueKey.of("skyblock.bits", Long.class);
    /** Name of the area inside the island as the sidebar shows it, for example {@code Village}. */
    public static final ValueKey<String> AREA = ValueKey.of("skyblock.area", String.class);

    private SkyblockValues() {
    }
}
