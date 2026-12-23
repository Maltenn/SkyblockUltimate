package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EtherwarpHit;
import io.github.maltenn.skyblockultimate.api.world.EtherwarpHit.Outcome;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Reuse a single cursor. No chunk loads, per-voxel objects or retained world references. */
final class EtherwarpRay {
    interface Cells {
        BlockState read(BlockPos pos);
    }

    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    EtherwarpHit trace(ClientLevel level, double ox, double oy, double oz,
                       double dx, double dy, double dz, int range, boolean sneak) {
        var source = level.getChunkSource();
        return walk(level, p -> {
            var chunk = source.getChunkNow(p.getX() >> 4, p.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockState(p);
        }, ox, oy, oz, dx, dy, dz, range, sneak);
    }

    // Distances are measured along the unit look vector. Cross all tied planes together:
    // touching a cell at a single corner doesn't enter it.
    EtherwarpHit walk(BlockGetter level, Cells cells, double ox, double oy, double oz,
                      double dx, double dy, double dz, int range, boolean sneak) {
        int x = (int) Math.floor(ox), y = (int) Math.floor(oy), z = (int) Math.floor(oz);
        double tx = boundary(ox, x, dx), ty = boundary(oy, y, dy), tz = boundary(oz, z, dz);
        double sx = Math.abs(1 / dx), sy = Math.abs(1 / dy), sz = Math.abs(1 / dz);
        double distance = 0;
        int limit = Math.clamp(range, 0, 61);
        while (distance <= limit) {
            var state = cells.read(cursor.set(x, y, z));
            if (state == null) return miss(Outcome.UNKNOWN, sneak);
            if (!state.isAir() && !passes(state, level, cursor)) {
                // Never reveal a wall the player cannot see.
                if (state.is(Blocks.BARRIER)) return miss(Outcome.UNKNOWN, sneak);
                var shape = state.getShape(level, cursor);
                Box outline = Box.block(x, y, z);
                if (!shape.isEmpty() && !Block.isShapeFullBlock(shape)) {
                    var b = shape.bounds();
                    outline = new Box(new Vec3(x + b.minX, y + b.minY, z + b.minZ),
                            new Vec3(x + b.maxX, y + b.maxY, z + b.maxZ));
                }
                var collision = state.getCollisionShape(level, cursor);
                int feet = y + (collision.isEmpty() ? 1 : Math.max(1, (int) Math.ceil(collision.max(Direction.Axis.Y))));
                Outcome outcome = Outcome.LANDS;
                for (int h = feet; h < feet + 2; h++) {
                    var above = cells.read(cursor.set(x, h, z));
                    if (above == null) return miss(Outcome.UNKNOWN, sneak);
                    if (obstructs(above, level, cursor)) {
                        outcome = Outcome.NO_ROOM;
                        break;
                    }
                }
                // Put the label just on the viewer's side, even under a low ceiling.
                double front = Math.max(0, distance - .08);
                double labelY = oy + dy * front;
                if (labelY >= y) labelY += .25;
                return new EtherwarpHit(outcome, sneak, new Vec3(x, y, z), outline,
                        new Vec3(ox + dx * front, labelY, oz + dz * front), distance);
            }
            distance = Math.min(tx, Math.min(ty, tz));
            if (tx == distance) { x += dx > 0 ? 1 : -1; tx += sx; }
            if (ty == distance) { y += dy > 0 ? 1 : -1; ty += sy; }
            if (tz == distance) { z += dz > 0 ? 1 : -1; tz += sz; }
        }
        return miss(Outcome.TOO_FAR, sneak);
    }

    private static double boundary(double origin, int cell, double direction) {
        if (direction == 0) return Double.POSITIVE_INFINITY;
        return ((direction > 0 ? cell + 1 : cell) - origin) / direction;
    }

    private static EtherwarpHit miss(Outcome outcome, boolean sneak) {
        return new EtherwarpHit(outcome, sneak, null, null, null, 0);
    }

    // Empty collision normally lets both the ray and player through. Some decorations
    // catch the ray only, while low fixtures may stop the player only.
    private static boolean catchesOnly(Block block) {
        return block instanceof SignBlock || block instanceof AbstractBannerBlock
                || block instanceof TripWireHookBlock || block instanceof BasePressurePlateBlock;
    }

    private static boolean obstructsOnly(Block block) {
        return block instanceof AbstractSkullBlock || block instanceof LadderBlock
                || block instanceof FlowerPotBlock || block instanceof ComparatorBlock || block instanceof RepeaterBlock;
    }

    private static boolean passes(BlockState state, BlockGetter level, BlockPos pos) {
        Block block = state.getBlock();
        return !catchesOnly(block) && (obstructsOnly(block) || block instanceof PistonHeadBlock
                || state.getCollisionShape(level, pos).isEmpty());
    }

    private static boolean obstructs(BlockState state, BlockGetter level, BlockPos pos) {
        return obstructsOnly(state.getBlock()) || !catchesOnly(state.getBlock()) && !passes(state, level, pos);
    }
}
