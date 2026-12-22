package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.BlockLine;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.slf4j.LoggerFactory;

final class ClientVisibleBlocks implements VisibleBlocks {
    private static final VisibleCube.Cell UNLOADED = new VisibleCube.Cell(null, false);
    private boolean failed;

    @Override public boolean available() { return !failed; }

    @Override
    public Optional<TargetBlock> aimed(double raise, int reach) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null || !Double.isFinite(raise)) return Optional.empty();
            var start = player.getEyePosition().add(0, Math.clamp(raise, 0, 1), 0);
            var end = start.add(player.getLookAngle().scale(Math.clamp(reach, 1, 24)));
            var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var p = hit.getBlockPos();
            String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString();
            return Optional.of(new TargetBlock(id, new Vec3(p.getX(), p.getY(), p.getZ())));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null) return Optional.empty();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            var states = new IdentityHashMap<BlockState, VisibleCube.Cell>();
            return VisibleCube.cube(new Vec3(eye.x(), eye.y(), eye.z()), corner, low, high, (x, y, z) -> {
                if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) return null;
                return states.computeIfAbsent(level.getBlockState(cursor.set(x, y, z)), state ->
                        new VisibleCube.Cell(state.isAir() ? null
                                : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), !state.isSolidRender()));
            }, end -> level.clip(new ClipContext(eye, new net.minecraft.world.phys.Vec3(end.x(), end.y(), end.z()),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS);
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<FacePlane> facePlane(int max) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null || !(client.hitResult instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var pos = hit.getBlockPos();
            var chunks = level.getChunkSource();
            if (!chunks.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return Optional.empty();
            var start = level.getBlockState(pos);
            if (start.isAir()) return Optional.empty();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            return FaceWalk.read(new Vec3(eye.x(), eye.y(), eye.z()),
                    BuiltInRegistries.BLOCK.getKey(start.getBlock()).toString(),
                    new Vec3(pos.getX(), pos.getY(), pos.getZ()), hit.getDirection().getName(), max, p -> {
                int x = (int) p.x(), z = (int) p.z();
                if (!chunks.hasChunk(x >> 4, z >> 4)) return FaceWalk.Cell.UNLOADED;
                var state = level.getBlockState(cursor.set(x, (int) p.y(), z));
                if (state == start) return FaceWalk.Cell.SAME;
                return state.isAir() ? FaceWalk.Cell.AIR : FaceWalk.Cell.OTHER;
            }, end -> blocker(level, player, eye, end), shape(start.getShape(level, pos)));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<BlockLine> line(int max) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null || !(client.hitResult instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var pos = hit.getBlockPos();
            var chunks = level.getChunkSource();
            if (!chunks.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return Optional.empty();
            var start = level.getBlockState(pos);
            if (start.isAir()) return Optional.empty();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            return LineWalk.read(new Vec3(eye.x(), eye.y(), eye.z()),
                    BuiltInRegistries.BLOCK.getKey(start.getBlock()).toString(),
                    new Vec3(pos.getX(), pos.getY(), pos.getZ()), hit.getDirection().getName(),
                    player.getDirection().getName(), player.isShiftKeyDown(), max, p -> {
                int x = (int) p.x(), z = (int) p.z();
                if (!chunks.hasChunk(x >> 4, z >> 4)) return FaceWalk.Cell.UNLOADED;
                var state = level.getBlockState(cursor.set(x, (int) p.y(), z));
                if (state.getBlock() == start.getBlock()) return FaceWalk.Cell.SAME;
                return state.isAir() ? FaceWalk.Cell.AIR : FaceWalk.Cell.OTHER;
            }, end -> blocker(level, player, eye, end), shape(start.getShape(level, pos)));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    private static Vec3 blocker(ClientLevel level, LocalPlayer player, net.minecraft.world.phys.Vec3 eye, Vec3 end) {
        var hit = level.clip(new ClipContext(eye, new net.minecraft.world.phys.Vec3(end.x(), end.y(), end.z()),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) return null;
        var p = hit.getBlockPos();
        return new Vec3(p.getX(), p.getY(), p.getZ());
    }

    /** The outline the game itself draws around the aimed block, as boxes; empty for a full cube. */
    private static List<Box> shape(VoxelShape outline) {
        if (outline.isEmpty() || Block.isShapeFullBlock(outline)) return List.of();
        var boxes = outline.toAabbs();
        if (boxes.size() > FacePlane.MAX_SHAPE) boxes = List.of(outline.bounds());
        return boxes.stream().map(b -> new Box(new Vec3(b.minX, b.minY, b.minZ), new Vec3(b.maxX, b.maxY, b.maxZ))).toList();
    }

    private void disable(Throwable failure) {
        failed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Visible block read disabled", failure);
    }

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
            disable(failure);
            return List.of();
        }
    }
}
