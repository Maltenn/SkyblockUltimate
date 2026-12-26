package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Digging;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.slf4j.LoggerFactory;

/** Remembers when the game began to break the block under the crosshair. It only looks: nothing is sent or changed. */
final class DigTimer {
    private static BlockPos at;
    private static BlockState state;
    private static Digging digging;
    private static boolean failed;

    private DigTimer() {}

    static Optional<Digging> read() {
        return Optional.ofNullable(digging);
    }

    static void tick(Minecraft client) {
        if (failed) return;
        try {
            if (client.level == null || client.gameMode == null || !client.gameMode.isDestroying()
                    || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
                stop();
                return;
            }
            BlockPos pos = hit.getBlockPos();
            BlockState now = client.level.getBlockState(pos);
            if (now.isAir()) {
                stop();
                return;
            }
            // Another kind of block in the same place is a new block: the old one is gone.
            if (digging != null && pos.equals(at) && now == state) return;
            at = pos.immutable();
            state = now;
            digging = new Digging(new TargetBlock(BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString(),
                    new Vec3(at.getX(), at.getY(), at.getZ())), System.currentTimeMillis());
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            stop();
            LoggerFactory.getLogger("skyblockultimate").warn("Break timing disabled", error);
        }
    }

    private static void stop() {
        at = null;
        state = null;
        digging = null;
    }
}
