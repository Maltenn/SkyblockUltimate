package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * Shows what a skill level costs in coins, for the skills that can be bought. The module that knows prices and recipes
 * publishes it, the one that keeps skill levels hands over to it: {@code /sbu skill alchemy 50}.
 */
@Experimental
public interface LevelBuyer {
    ValueKey<LevelBuyer> BUYER = ValueKey.of("skyblock.level_buyer", LevelBuyer.class);

    /** The highest level of a skill that can be bought, 0 when it can't. */
    int highest(String skill);

    /**
     * Opens the page. Client thread only.
     *
     * @param xp all XP of the skill now, asked again while the page is open; empty while nobody knows
     * @return false without a game window
     */
    boolean open(String skill, int level, Supplier<OptionalDouble> xp);
}
