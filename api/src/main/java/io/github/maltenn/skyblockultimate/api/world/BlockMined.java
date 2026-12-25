package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/**
 * A block the player mined, told once per block. Works whether the client predicts the break
 * ({@link BlockBroken}) or, as on the mining islands, only the server takes away the block the
 * player was digging. Blocks that other players or Mining Spread break are not told. It comes
 * before the {@link BlockChanged} of the same block.
 *
 * @param block the vanilla id before the break
 * @param position the integer block corner
 */
@Experimental
public record BlockMined(String block, Vec3 position, long atMillis) implements Event {}
