package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.world.GroundReader;
import io.github.maltenn.skyblockultimate.platform.world.RealChunks;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.level.material.WaterFluid;
import org.slf4j.LoggerFactory;

/** How high the server's blocks can be stood on. */
final class ClientGround implements GroundReader.Source {
    private static final Id COST = Id.of("reading.ground");
    private static final int AGAIN = 100;
    private final GroundReader reader;
    private final Map<BlockState, Byte> heights = new IdentityHashMap<>();
    private ClientLevel level;
    private final BooleanSupplier heard;
    private boolean failed;
    private int deaf;

    /** @param heard whether single block changes reach {@link #changed} */
    ClientGround(GroundReader reader, BooleanSupplier heard) {
        this.reader = reader;
        this.heard = heard;
        reader.setSource(this);
    }

    @Override public boolean available() { return !failed; }

    boolean wanted() { return !failed && reader.reading(); }

    void tick(Minecraft client) {
        if (!wanted()) {
            level = null; // or a world that was left stays in memory
            return;
        }
        Id before = CostMeter.enter(COST);
        try {
            if (level != client.level) {
                level = client.level;
                reader.reset();
            }
            // Without the hook for changed blocks the boxes are read again every five seconds.
            if (level != null && !heard.getAsBoolean() && ++deaf >= AGAIN) {
                deaf = 0;
                reader.again();
            }
            if (level != null) reader.tick();
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
        } finally {
            CostMeter.leave(before);
        }
    }

    void changed(BlockState state, BlockPos pos) {
        if (!wanted()) return;
        try {
            reader.changed(pos.getX(), pos.getY(), pos.getZ(), height(state));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
        }
    }

    private void disable(Throwable failure) {
        failed = true;
        level = null;
        reader.reset();
        LoggerFactory.getLogger("skyblockultimate").warn("Ground reading disabled", failure);
    }

    @Override
    public GroundReader.Section read(int x, int y, int z, byte[] into) {
        if (!RealChunks.has(level.getChunkSource(), x, z)) return GroundReader.Section.UNLOADED;
        int index = level.getSectionIndexFromSectionY(y);
        var sections = level.getChunk(x, z).getSections();
        if (index < 0 || index >= sections.length || sections[index].hasOnlyAir()) return GroundReader.Section.EMPTY;
        var section = sections[index];
        BlockState last = null;
        byte height = 0;
        for (int at = 0; at < 4096; at++) {
            // Neighbours are mostly alike.
            var state = section.getBlockState(at & 15, at >> 8, at >> 4 & 15);
            if (state != last) {
                last = state;
                height = height(state);
            }
            into[at] = height;
        }
        return GroundReader.Section.READ;
    }

    private byte height(BlockState state) {
        Byte known = heights.get(state);
        if (known == null) heights.put(state, known = (byte) solid(state));
        return known;
    }

    /** A block that cannot say its shape without its world stands in the way: no way leads through it. */
    private static int solid(BlockState state) {
        try {
            return measure(state);
        } catch (RuntimeException failure) {
            return 16;
        }
    }

    static int measure(BlockState state) {
        if (state.isAir()) return GroundBlocks.FREE;
        if (state.getFluidState().getType() instanceof LavaFluid) return GroundBlocks.LAVA;
        if (state.is(BlockTags.CLIMBABLE)) return GroundBlocks.LADDER;
        // A closed door is a wall: Hypixel lets no hand open the doors of its maps.
        boolean open = state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
        var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (open || shape.isEmpty()) return state.getFluidState().getType() instanceof WaterFluid ? GroundBlocks.WATER : GroundBlocks.FREE;
        return Math.clamp((int) Math.ceil(shape.max(Direction.Axis.Y) * 16 - .01), 1, 24);
    }
}
