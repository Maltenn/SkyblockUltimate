package io.github.maltenn.skyblockultimate.platform.terrain;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Remembered ground of one chunk with its light, from one section below the world to one above.
 *
 * <p>The renderer needs a section's blocks only while it builds that section, and never those of caves
 * nobody sees. So the ground stays packed, in the very bytes the book holds, and each section is unpacked
 * when something reads it, on whatever thread that is. What nobody read for a while is let go again
 * ({@link #rest}). What it says never changes, so unpacking twice gives the same.
 */
final class FarColumn {
    /** One section's blocks and light. Without blocks above and below the world, without sky light where there is none. */
    record Slot(boolean solid, PalettedContainer<BlockState> states, PalettedContainerRO<Holder<Biome>> biomes, DataLayer block,
            DataLayer sky) {}

    /** Long enough for a chunk worker to finish what it began, also on a slow PC; if not, it unpacks once more. */
    private static final int LINGER = 100;
    /** Client ticks, only to tell how long ago something was read. */
    private static volatile int clock;

    private final int x, z;
    private final Level level;
    /** Made when the renderer first asks, and let go with the unpacked ground. */
    private volatile Remembered chunk;
    /** Any thread reads and writes. Two threads may unpack the same slot: both get the same ground, one stays. */
    private final AtomicReferenceArray<Slot> open;
    private volatile byte[] packed;
    private volatile boolean opened;
    private volatile int read;
    /** Slots the writer thread was asked to unpack. Client thread. */
    private boolean[] asked;

    /** From the book. */
    FarColumn(Level level, int x, int z, byte[] packed) {
        this(level, x, z, new AtomicReferenceArray<>(TerrainCodec.slots(packed)), packed);
    }

    /** Just left by the player: its slots are still the game's own, until they are packed. */
    FarColumn(Level level, int x, int z, Slot[] slots) {
        this(level, x, z, new AtomicReferenceArray<>(slots), null);
        opened = true;
        read = clock;
    }

    private FarColumn(Level level, int x, int z, AtomicReferenceArray<Slot> open, byte[] packed) {
        this.level = level;
        this.x = x;
        this.z = z;
        this.open = open;
        this.packed = packed;
    }

    int x() { return x; }

    int z() { return z; }

    int slots() { return open.length(); }

    /** False when a section has only air. */
    boolean solid(int index) {
        byte[] from = packed;
        // Still open while there is nothing to unpack it from.
        return from == null ? open.get(index).solid : TerrainCodec.solid(from, index);
    }

    /** What the renderer takes for the loaded chunk. Any thread. */
    LevelChunk chunk() {
        var made = chunk;
        if (made != null) return made;
        var none = level.palettedContainerFactory();
        var states = none.createForBlockStates();
        var biomes = none.createForBiomes();
        var sections = new LevelChunkSection[open.length() - 2];
        for (int i = 0; i < sections.length; i++) sections[i] = new Section(this, i + 1, solid(i + 1), states, biomes);
        made = new Remembered(level, new ChunkPos(x, z), sections);
        chunk = made;
        opened = true;
        return made;
    }

    /** Any thread. */
    Slot slot(int index) {
        int now = clock;
        if (read != now) read = now;
        Slot slot = open.get(index);
        if (slot != null) return slot;
        slot = TerrainCodec.unpack(level, packed, index);
        open.set(index, slot);
        opened = true;
        return slot;
    }

    /** Any thread: null where nothing is remembered. */
    DataLayer light(boolean sky, int index) {
        if (index < 0 || index >= open.length()) return null;
        Slot slot = slot(index);
        return sky ? slot.sky : slot.block;
    }

    /** Whether a slot and those above and below are unpacked; if not, the worker does it. Client thread. */
    boolean ready(int index, Executor worker) {
        boolean all = true;
        for (int i = Math.max(0, index - 1); i <= Math.min(open.length() - 1, index + 1); i++) {
            if (open.get(i) != null) continue;
            all = false;
            if (asked == null) asked = new boolean[open.length()];
            if (asked[i]) continue;
            asked[i] = true;
            int wanted = i;
            worker.execute(() -> slot(wanted));
        }
        // What was asked for must still be there when all of it is.
        read = clock;
        return all;
    }

    /**
     * Unpacks what can be seen from outside, for a renderer that takes it all at once. To build a section it
     * also reads the ones above and below, so those are unpacked with it.
     */
    void unpackSeen() {
        read = clock;
        chunk();
        byte[] from = packed;
        if (from == null) return;
        int last = open.length() - 1;
        for (int i = 0; i <= last; i++) {
            if (TerrainCodec.seen(from, i) || i > 0 && TerrainCodec.seen(from, i - 1) || i < last && TerrainCodec.seen(from, i + 1)) slot(i);
        }
    }

    /** From now on the unpacked ground can go. */
    void packed(byte[] bytes) {
        packed = bytes;
    }

    /** It waited for its turn to be shown: what was unpacked for it stays for the renderer. */
    void fresh() {
        read = clock;
    }

    /** Lets go of what nobody reads any more. Client thread. */
    void rest() {
        if (!opened || packed == null || clock - read <= LINGER) return;
        opened = false;
        asked = null;
        chunk = null;
        for (int i = 0; i < open.length(); i++) open.set(i, null);
    }

    static void tick() {
        clock = clock + 1;
    }

    /** Handed to the renderer in place of a section that was loaded. */
    private static final class Section extends LevelChunkSection {
        private final FarColumn column;
        private final int slot;
        private final boolean solid;

        Section(FarColumn column, int slot, boolean solid, PalettedContainer<BlockState> none, PalettedContainerRO<Holder<Biome>> nowhere) {
            super(none, nowhere);
            this.column = column;
            this.slot = slot;
            this.solid = solid;
        }

        @Override
        public boolean hasOnlyAir() { return !solid; }

        @Override
        public PalettedContainer<BlockState> getStates() { return column.slot(slot).states; }

        @Override
        public PalettedContainerRO<Holder<Biome>> getBiomes() { return column.slot(slot).biomes; }

        @Override
        public BlockState getBlockState(int x, int y, int z) { return getStates().get(x, y, z); }

        @Override
        public FluidState getFluidState(int x, int y, int z) { return getBlockState(x, y, z).getFluidState(); }

        @Override
        public Holder<Biome> getBiome(int x, int y, int z) { return getBiomes().get(x, y, z); }

        @Override
        public boolean maybeHas(java.util.function.Predicate<BlockState> wanted) { return getStates().maybeHas(wanted); }

        @Override
        public LevelChunkSection copy() { return new LevelChunkSection(getStates().copy(), getBiomes().copy()); }
    }

    /**
     * Never handed to game logic, and never changed. Without block entities: the game does not draw those
     * this far away. Without height maps and the like, which only game logic asks for.
     */
    private static final class Remembered extends LevelChunk {
        private static final LevelChunkTicks<Block> NO_BLOCKS = new LevelChunkTicks<>();
        private static final LevelChunkTicks<Fluid> NO_FLUIDS = new LevelChunkTicks<>();

        Remembered(Level level, ChunkPos pos, LevelChunkSection[] sections) {
            super(level, pos, UpgradeData.EMPTY, NO_BLOCKS, NO_FLUIDS, 0L, sections, null, null);
            heightmaps.clear();
            skyLightSources = null;
        }

        @Override
        public BlockState setBlockState(BlockPos pos, BlockState state, int flags) {
            return null;
        }
    }
}
