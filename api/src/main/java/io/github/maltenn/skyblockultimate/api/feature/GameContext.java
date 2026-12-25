package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/**
 * Where the player currently is, as far as feature scopes care.
 *
 * @param onHypixel connected to the Hypixel network
 * @param onSkyblock in a SkyBlock server
 * @param island id of the current SkyBlock island as sent by the Hypixel Mod API, if known.
 *     A string and not an enum, because Hypixel adds islands without warning.
 * @param visiting on another player's island or Garden; false until the sidebar title says so
 */
@Experimental
public record GameContext(boolean onHypixel, boolean onSkyblock, Optional<String> island, boolean visiting) {
    public static final GameContext NOWHERE = new GameContext(false, false, Optional.empty(), false);

    public GameContext {
        island = island == null ? Optional.empty() : island;
        if (onSkyblock && !onHypixel) {
            throw new IllegalArgumentException("onSkyblock requires onHypixel");
        }
        if (island.isPresent() && !onSkyblock) {
            throw new IllegalArgumentException("an island requires onSkyblock");
        }
    }

    public GameContext(boolean onHypixel, boolean onSkyblock, Optional<String> island) {
        this(onHypixel, onSkyblock, island, false);
    }

    public GameContext visiting(boolean value) {
        return value == visiting ? this : new GameContext(onHypixel, onSkyblock, island, value);
    }

    public static GameContext skyblock(String island) {
        return new GameContext(true, true, Optional.ofNullable(island));
    }
}
