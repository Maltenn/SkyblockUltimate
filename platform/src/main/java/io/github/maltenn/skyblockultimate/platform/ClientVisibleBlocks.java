package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import org.slf4j.LoggerFactory;

final class ClientVisibleBlocks implements VisibleBlocks {
    private static final VisibleCube.Cell UNLOADED = new VisibleCube.Cell(null, false);
    private boolean failed;

    @Override public boolean available() { return !failed; }

    @Override
    public List<VisibleBlock> near(Set<String> ids, int radius) {
        if (failed || ids.isEmpty()) return List.of();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null) return List.of();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            var states = new IdentityHashMap<BlockState, VisibleCube.Cell>();
            return VisibleCube.read(new Vec3(eye.x(), eye.y(), eye.z()), radius, (x, y, z) -> {
                if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) return UNLOADED;
                var state = level.getBlockState(cursor.set(x, y, z));
                return states.computeIfAbsent(state, key -> {
                    String id = BuiltInRegistries.BLOCK.getKey(key.getBlock()).toString();
                    return new VisibleCube.Cell(ids.contains(id) ? id : null, !key.isSolidRender());
                });
            }, end -> level.clip(new ClipContext(eye, new net.minecraft.world.phys.Vec3(end.x(), end.y(), end.z()),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS);
        } catch (RuntimeException | LinkageError failure) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Visible block read disabled", failure);
            return List.of();
        }
    }
}
