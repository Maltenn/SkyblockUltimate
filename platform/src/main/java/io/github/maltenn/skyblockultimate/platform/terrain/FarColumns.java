package io.github.maltenn.skyblockultimate.platform.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;

/** The remembered columns in view. The client thread writes, chunk workers read without locks. */
public final class FarColumns {
    /** Wider than any distance we draw, so two columns in view never share a slot. */
    private static final int SIDE = 128;
    private final AtomicReferenceArray<FarColumn> slots = new AtomicReferenceArray<>(SIDE * SIDE);
    private final int bottom;
    private volatile int size;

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

    public LevelChunk chunk(int x, int z) {
        FarColumn column = at(x, z);
        return column == null ? null : column.chunk();
    }

    int size() { return size; }

    void put(FarColumn column) {
        if (slots.getAndSet(slot(column.x(), column.z()), column) == null) size++;
    }

    boolean remove(int x, int z) {
        if (at(x, z) == null) return false;
        slots.set(slot(x, z), null);
        size--;
        return true;
    }

    /** Client thread only. */
    List<FarColumn> all() {
        List<FarColumn> all = new ArrayList<>(size);
        for (int i = 0; i < slots.length() && all.size() < size; i++) {
            var column = slots.get(i);
            if (column != null) all.add(column);
        }
        return all;
    }

    /** Null where nothing is remembered. */
    public DataLayer light(boolean sky, int sectionX, int sectionY, int sectionZ) {
        FarColumn column = at(sectionX, sectionZ);
        if (column == null) return null;
        DataLayer[] layers = sky ? column.sky() : column.block();
        int index = sectionY - bottom;
        return layers == null || index < 0 || index >= layers.length ? null : layers[index];
    }

    /** -1 where nothing is remembered. */
    public int light(boolean sky, BlockPos pos) {
        DataLayer layer = light(sky, pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
        return layer == null ? -1 : layer.get(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }
}
