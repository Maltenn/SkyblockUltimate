package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Where a short teleport (Instant Transmission, Wither Impact and the like) ends. How the server decides it, in steps
 * of one block along the view with room for feet and head, is taken from Skyblocker's PredictiveSmoothAOTE.java
 * (LGPL-3.0-or-later). Like there, a few walls that meet at a corner can still differ.
 */
final class TeleportRay {
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    /** The block the player stands on afterwards, or null when nothing is known or nothing would happen. */
    Vec3 floor(BlockGetter level, EtherwarpRay.Cells cells, double ox, double oy, double oz,
            double dx, double dy, double dz, int range) {
        int steps = 0;
        int ground = Integer.MIN_VALUE;
        for (int step = 0; step <= range; step++) {
            double px = ox + dx * step;
            double py = oy + dy * step;
            double pz = oz + dz * step;
            int x = (int) Math.floor(px);
            int y = (int) Math.floor(py);
            int z = (int) Math.floor(pz);
            var here = cells.read(cursor.set(x, y, z));
            if (here == null) return null;
            boolean open = passes(here, level);
            if (open) {
                var head = cells.read(cursor.set(x, y + 1, z));
                if (head == null) return null;
                // A low ceiling over the start only counts when the view points up into it.
                double ahead = py + dy * .2;
                open = passes(head, level) || step == 0 && ahead - Math.floor(ahead) <= .495;
            }
            if (!open) {
                if (step == 0) return null;
                break;
            }
            if (y == ground) break;
            steps = step;
            var below = cells.read(cursor.set(x, y - 1, z));
            if (below == null) return null;
            // Skimming the floor: going any lower ends the jump here.
            if (py - y < .31 && solid(below, level)) ground = y - 1;
        }
        if (steps == 0) return null;
        int x = (int) Math.floor(ox + dx * steps);
        int y = (int) Math.floor(oy + dy * steps);
        int z = (int) Math.floor(oz + dz * steps);
        // The ray starts at the eyes: the player ends in this cell and may drop one block. Deeper is a fall.
        for (int down = 1; down <= 2; down++) {
            var under = cells.read(cursor.set(x, y - down, z));
            if (under == null || under.is(Blocks.BARRIER)) return null;
            if (solid(under, level)) return new Vec3(x, y - down, z);
        }
        return null;
    }

    private boolean passes(BlockState state, BlockGetter level) {
        if (state.isAir()) return true;
        var block = state.getBlock();
        return state.getCollisionShape(level, cursor).isEmpty() || block instanceof CarpetBlock
                || block instanceof FlowerPotBlock || block instanceof WebBlock
                || state.is(Blocks.SNOW) && state.getValue(BlockStateProperties.LAYERS) <= 3;
    }

    private boolean solid(BlockState state, BlockGetter level) {
        var shape = state.getCollisionShape(level, cursor);
        return !shape.isEmpty() && (shape.bounds().maxY >= 1 || state.is(Blocks.MUD));
    }
}
