package io.github.maltenn.skyblockultimate.platform.world;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Whether the player can see a standing figure. The game's own line of sight goes to the eyes alone and stops at ice and
 * glass, and a figure sunk into the ground or frozen in ice is then never in sight although it is on the screen.
 */
public final class StandSight {
    private static final double[][] BODY = {{0, 1.25, 0}, {0, 1.7, 0}, {.3, 1.25, 0}, {-.3, 1.25, 0}, {0, 1.25, .3},
            {0, 1.25, -.3}, {0, .5, 0}};
    private static final double REACH = 64;

    private StandSight() {}

    public static boolean sees(ClientLevel level, LocalPlayer player, double x, double y, double z) {
        Vec3 eye = player.getEyePosition();
        if (eye.distanceToSqr(x, y + 1, z) > REACH * REACH) return false;
        BlockPos feet = BlockPos.containing(x, y, z);
        for (double[] part : BODY) {
            if (clear(level, player, eye, new Vec3(x + part[0], y + part[1], z + part[2]), feet)) return true;
        }
        return false;
    }

    private static boolean clear(ClientLevel level, LocalPlayer player, Vec3 eye, Vec3 end, BlockPos feet) {
        var context = CollisionContext.of(player);
        return BlockGetter.traverseBlocks(eye, end, level, (world, pos) -> {
            // What the figure stands in is drawn around it, not in front of it.
            if (pos.getX() == feet.getX() && pos.getZ() == feet.getZ() && (pos.getY() == feet.getY() || pos.getY() == feet.getY() + 1)) {
                return null;
            }
            if (!RealChunks.has(world.getChunkSource(), pos.getX() >> 4, pos.getZ() >> 4)) return false;
            var state = world.getBlockState(pos);
            if (state.isAir() || !state.canOcclude()) return null;
            return state.getVisualShape(world, pos, context).clip(eye, end, pos) == null ? null : false;
        }, world -> true);
    }
}
