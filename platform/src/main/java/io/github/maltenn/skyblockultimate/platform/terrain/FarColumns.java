package io.github.maltenn.skyblockultimate.platform.terrain;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;

/** The remembered columns in view. The client thread writes, chunk workers read without locks. */
public final class FarColumns {
    /** Wider than any distance we draw, so two columns in view never share a slot. */
    private static final int SIDE = 128;
    private final AtomicReferenceArray<FarColumn> slots = new AtomicReferenceArray<>(SIDE * SIDE);
    /** The same, to go through them. Client thread. */
    private final Long2ObjectOpenHashMap<FarColumn> all = new Long2ObjectOpenHashMap<>();
    private final int bottom;

    /** @param bottom the lowest section that holds light, one below the world */
    FarColumns(int bottom) {
        this.bottom = bottom;
    }

    private static int slot(int x, int z) {
        return (z & SIDE - 1) * SIDE + (x & SIDE - 1);
    }

    FarColumn at(int x, int z) {
        FarColumn column = slots.get(slot(x, z));
        return column != null && column.x() == x && column.z() == z ? column : null;
    }

    /** Any thread. */
    boolean has(int x, int z) {
        return at(x, z) != null;
    }

    public LevelChunk chunk(int x, int z) {
        FarColumn column = at(x, z);
        return column == null ? null : column.chunk();
    }

    int size() { return all.size(); }

    void put(FarColumn column) {
        FarColumn last = slots.getAndSet(slot(column.x(), column.z()), column);
        if (last != null) all.remove(ChunkPos.pack(last.x(), last.z()));
        all.put(ChunkPos.pack(column.x(), column.z()), column);
    }

    boolean remove(int x, int z) {
        if (at(x, z) == null) return false;
        slots.set(slot(x, z), null);
        all.remove(ChunkPos.pack(x, z));
        return true;
    }

    /** Client thread only. Put and remove nothing meanwhile. */
    Collection<FarColumn> all() {
        return all.values();
    }

    /** The slot of a section in every column. */
    int index(int sectionY) {
        return sectionY - bottom;
    }

    /** Null where nothing is remembered. */
    public DataLayer light(boolean sky, int sectionX, int sectionY, int sectionZ) {
        FarColumn column = at(sectionX, sectionZ);
        if (column == null) return null;
        return column.light(sky, sectionY - bottom);
    }

    /** -1 where nothing is remembered. */
    public int light(boolean sky, BlockPos pos) {
        DataLayer layer = light(sky, pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
        return layer == null ? -1 : layer.get(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }
}
