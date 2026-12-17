package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class SecretClickTest {
    private static final Vec3 EYE = new Vec3(.5, .5, .5);
    private static final Vec3 LOOK = new Vec3(0, 0, 4);

    private BlockSeen chest(double x, double z) {
        return new BlockSeen("minecraft:chest", new Vec3(x, 0, z), BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    @Test
    void nearestWithinReach() {
        var near = chest(0, 3);
        assertEquals(new SecretClick(near.block(), near.position()),
                SecretClick.target(EYE, LOOK, List.of(chest(0, 5), near)).orElseThrow());
        assertTrue(SecretClick.target(EYE, new Vec3(0, 0, 0), List.of(near)).isEmpty());
        assertTrue(SecretClick.target(EYE, LOOK, List.of(chest(.81, 2), chest(0, -1), chest(0, 6.1))).isEmpty());
    }

    @Test
    void placedSecretsOnly() {
        var p = new Vec3(0, 0, 2);
        assertTrue(SecretClick.target(EYE, LOOK, List.of(
                new BlockSeen("minecraft:player_head", p, BlockSeen.Holder.WORN, OptionalInt.of(1)),
                new BlockSeen("minecraft:player_head", p, BlockSeen.Holder.CARRIED, OptionalInt.of(2)),
                new BlockSeen("minecraft:stone", p, BlockSeen.Holder.PLACED, OptionalInt.empty()))).isEmpty());
    }
}
