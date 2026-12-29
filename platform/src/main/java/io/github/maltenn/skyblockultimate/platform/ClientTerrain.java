package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.world.TerrainCodes;
import io.github.maltenn.skyblockultimate.core.world.TerrainSource;
import io.github.maltenn.skyblockultimate.core.world.WalkedPathBook;
import io.github.maltenn.skyblockultimate.platform.world.RealChunks;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.level.material.WaterFluid;
import org.slf4j.LoggerFactory;

/** Copies loaded chunks for the map of the ground. What a block is stays here: only how it can be stood on goes on. */
final class ClientTerrain implements TerrainSource {
    /** Thinner than this nobody walks on it. */
    private static final double THIN = 0.6;
    /** One for the client thread and one for the worker. */
    private final Map<BlockState, Byte> here = new IdentityHashMap<>(), there = new IdentityHashMap<>();
    private final WalkedPathBook paths;
    private boolean failed;

    ClientTerrain(WalkedPathBook paths) {
        this.paths = paths;
        paths.setTerrain(this);
    }

    boolean wanted() { return !failed && paths.surveying(); }

    /** Only what changes the ground counts: a mined ore that turns into another block does not. */
    void changed(BlockState before, BlockState after, BlockPos pos) {
        if (!wanted()) return;
        try {
            if (code(before, here) != code(after, here)) paths.changed(pos.getX() >> 4, pos.getZ() >> 4);
        } catch (RuntimeException | LinkageError failure) {
            fail(failure);
        }
    }

    private void fail(Throwable failure) {
        failed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Reading the ground disabled", failure);
    }

    @Override
    public boolean available() {
        var client = Minecraft.getInstance();
        return !failed && client.level != null && client.player != null;
    }

    @Override public int chunkX() { return Minecraft.getInstance().player.getBlockX() >> 4; }
    @Override public int chunkZ() { return Minecraft.getInstance().player.getBlockZ() >> 4; }
    @Override public int radius() { return Minecraft.getInstance().options.getEffectiveRenderDistance() + 1; }
    @Override public int lowest() { return Minecraft.getInstance().level.getMinSectionY(); }

    @Override
    public Supplier<byte[][]> copy(int x, int z) {
        try {
            var level = Minecraft.getInstance().level;
            if (!RealChunks.has(level.getChunkSource(), x, z)) return null;
            var sections = level.getChunk(x, z).getSections();
            var copies = new ArrayList<PalettedContainer<BlockState>>(sections.length);
            for (var section : sections) copies.add(section.hasOnlyAir() ? null : section.getStates().copy());
            return () -> codes(copies);
        } catch (RuntimeException | LinkageError failure) {
            fail(failure);
            return null;
        }
    }

    private byte[][] codes(List<PalettedContainer<BlockState>> sections) {
        byte[][] codes = new byte[sections.size()][];
        for (int i = 0; i < codes.length; i++) {
            var section = sections.get(i);
            if (section == null) continue;
            byte[] into = codes[i] = new byte[4096];
            BlockState last = null;
            byte code = 0;
            for (int at = 0; at < 4096; at++) {
                // Neighbours are mostly alike.
                var state = section.get(at & 15, at >> 8, at >> 4 & 15);
                if (state != last) {
                    last = state;
                    code = code(state, there);
                }
                into[at] = code;
            }
        }
        return codes;
    }

    private static byte code(BlockState state, Map<BlockState, Byte> known) {
        Byte code = known.get(state);
        if (code == null) known.put(state, code = (byte) safely(state));
        return code;
    }

    /** A block that cannot say its shape without its world stands in the way. */
    private static int safely(BlockState state) {
        try {
            return measure(state);
        } catch (RuntimeException failure) {
            return TerrainCodes.SOLID;
        }
    }

    static int measure(BlockState state) {
        if (state.isAir()) return TerrainCodes.FREE;
        var block = state.getBlock();
        if (state.getFluidState().getType() instanceof LavaFluid || block instanceof BaseFireBlock || state.is(Blocks.CACTUS)
                || state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY)
                || block instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) return TerrainCodes.HARM;
        if (state.is(BlockTags.CLIMBABLE)) return TerrainCodes.LADDER;
        // Hypixel lets no hand open the doors of its maps, and nobody is led along an invisible wall.
        boolean open = block instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
        if (state.is(Blocks.BARRIER)) return TerrainCodes.SOLID;
        var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (open || shape.isEmpty()) return state.getFluidState().getType() instanceof WaterFluid ? TerrainCodes.WATER : TerrainCodes.FREE;
        if (block instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM) return TerrainCodes.STAIR;
        if (Math.min(shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X), shape.max(Direction.Axis.Z) - shape.min(Direction.Axis.Z)) < THIN) {
            return TerrainCodes.SOLID;
        }
        return Math.clamp((int) Math.ceil(shape.max(Direction.Axis.Y) * 16 - .01), 1, 24);
    }
}
