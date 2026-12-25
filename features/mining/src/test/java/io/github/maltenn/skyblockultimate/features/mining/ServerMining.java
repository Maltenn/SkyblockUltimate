package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;

/** Blocks taken away by the server, as on the mining islands: no predicted break, in the order the platform tells it. */
final class ServerMining {
    private ServerMining() {}

    /** The player dug the block until the server took it. */
    static void own(ReplayHarness game, String block, Vec3 at, long now) {
        game.session().minedBlocks().digging(at, now);
        gone(game, block, at, now);
    }

    /** Somebody else's block, or one of Mining Spread's: the player never dug it. */
    static void gone(ReplayHarness game, String block, Vec3 at, long now) {
        game.session().minedBlocks().changed(block, "minecraft:air", at, now);
        game.kernel().events().post(new BlockChanged(block, "minecraft:air", at, now));
    }
}
