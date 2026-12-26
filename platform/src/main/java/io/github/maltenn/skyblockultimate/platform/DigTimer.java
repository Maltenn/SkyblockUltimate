package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Digging;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.slf4j.LoggerFactory;

/** Remembers when the game began to break the block under the crosshair. It only looks: nothing is sent or changed. */
final class DigTimer {
    private static BlockPos at;
    private static BlockState state;
    private static ItemStack tool = ItemStack.EMPTY;
    private static Digging digging;
    private static boolean failed;

    private DigTimer() {}

    static Optional<Digging> read() {
        return Optional.ofNullable(digging);
    }

    static void tick(Minecraft client) {
        if (failed) return;
        try {
            if (client.level == null || client.player == null || client.gameMode == null || !client.gameMode.isDestroying()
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
            dig(pos, now, client.player.getMainHandItem(), System.currentTimeMillis());
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            stop();
            LoggerFactory.getLogger("skyblockultimate").warn("Break timing disabled", error);
        }
    }

    static void dig(BlockPos pos, BlockState now, ItemStack hand, long millis) {
        // Another kind of block in the same place is a new block: the old one is gone. The rest is the game's own rule
        // (sameDestroyTarget): a drill whose lore shows less fuel starts the block again.
        if (digging != null && pos.equals(at) && now == state && ItemStack.isSameItemSameComponents(tool, hand)) return;
        at = pos.immutable();
        state = now;
        // The stack itself and no copy, as the game keeps it.
        tool = hand;
        digging = new Digging(new TargetBlock(BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString(),
                new Vec3(at.getX(), at.getY(), at.getZ())), millis);
    }

    static void stop() {
        at = null;
        state = null;
        tool = ItemStack.EMPTY;
        digging = null;
    }
}
