package io.github.maltenn.skyblockultimate.platform.render;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.Predicate;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Reuse a clear corridor only while it contains both ends of the current sight line. */
final class DropSight {
    static final int BUDGET = 24;
    static final double SIDE = 0.55;
    static final double VERTICAL = 0.11;
    private static final Comparator<Entry> NEAREST = Comparator.comparingDouble((Entry e) -> e.distance)
            .thenComparingInt(e -> e.id);
    private final Int2ObjectOpenHashMap<Entry> cache = new Int2ObjectOpenHashMap<>();
    private final ArrayList<Entry> frame = new ArrayList<>();
    private int remaining;
    private long generation;

    static final class Entry {
        final int id;
        EntityRenderState state;
        double distance;
        int color;
        Vec3 from;
        Vec3 to;
        boolean clear;
        long next;
        long checked;
        long seen;

        Entry(int id) { this.id = id; }

        private boolean inside(Vec3 origin, double x, double y, double z) {
            return Math.abs(x - origin.x) <= SIDE && Math.abs(z - origin.z) <= SIDE
                    && Math.abs(y - origin.y) <= VERTICAL;
        }
    }

    void tick() {
        resetFrame();
        remaining = BUDGET;
        if (++generation % 24 == 0 && !cache.isEmpty()) {
            cache.values().removeIf(e -> generation - e.seen > 24);
        }
    }

    void clear() {
        resetFrame();
        cache.clear();
    }

    private void resetFrame() {
        for (int i = 0; i < frame.size(); i++) frame.get(i).state = null;
        frame.clear();
    }

    void collect(int id, EntityRenderState state, int color) {
        Entry entry = cache.get(id);
        if (entry == null) {
            if (cache.size() >= 2048) return;
            entry = new Entry(id);
            cache.put(id, entry);
        }
        if (entry.state != null) return;
        entry.seen = generation;
        entry.state = state;
        entry.color = color;
        frame.add(entry);
    }

    void invalidate(BlockPos pos) {
        if (cache.isEmpty()) return;
        for (Entry e : cache.values()) {
            if (!e.clear) continue;
            if (pos == null || (between(pos.getX(), e.from.x, e.to.x)
                    && between(pos.getY(), e.from.y, e.to.y)
                    && between(pos.getZ(), e.from.z, e.to.z))) e.clear = false;
        }
    }

    private static boolean between(int block, double a, double b) {
        return block + 1 >= Math.min(a, b) - SIDE && block <= Math.max(a, b) + SIDE;
    }

    // Cover each segment with a box expanded by the maximum allowed movement at either end.
    // Reject partial blocks too. A missed highlight is safer than a stale positive at a corner.
    static boolean clear(Vec3 start, Vec3 end, Predicate<BlockPos> air) {
        int steps = Math.max(1, (int) Math.ceil(start.distanceTo(end)));
        var pos = new BlockPos.MutableBlockPos();
        double x = start.x, y = start.y, z = start.z;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double nx = start.x + (end.x - start.x) * t;
            double ny = start.y + (end.y - start.y) * t;
            double nz = start.z + (end.z - start.z) * t;
            int minX = (int) Math.floor(Math.min(x, nx) - SIDE);
            int minY = (int) Math.floor(Math.min(y, ny) - VERTICAL);
            int minZ = (int) Math.floor(Math.min(z, nz) - SIDE);
            for (int bx = minX; bx <= Math.max(x, nx) + SIDE; bx++) {
                for (int by = minY; by <= Math.max(y, ny) + VERTICAL; by++) {
                    for (int bz = minZ; bz <= Math.max(z, nz) + SIDE; bz++) {
                        if (!air.test(pos.set(bx, by, bz))) return false;
                    }
                }
            }
            x = nx;
            y = ny;
            z = nz;
        }
        return true;
    }

    boolean empty() { return frame.isEmpty(); }

    void finish(Vec3 camera, int range, int limit, Predicate<Entry> visible) {
        for (int i = 0; i < frame.size(); i++) {
            Entry e = frame.get(i);
            e.distance = camera.distanceToSqr(e.state.x, e.state.y, e.state.z);
        }
        frame.sort(NEAREST);
        for (int i = 0; i < frame.size(); i++) {
            Entry e = frame.get(i);
            var state = e.state;
            if (e.distance > range * range) break;
            if (state.outlineColor != 0 || state.isInvisible) continue;
            double y = state.y + 0.125;
            // Walking leaves the corridor before the next check is due. Look again at the next tick, or
            // the outline blinks.
            boolean left = e.clear && generation > e.checked && !(e.inside(e.from, camera.x, camera.y, camera.z)
                    && e.inside(e.to, state.x, y, state.z));
            if (generation >= e.next || left) {
                if (remaining == 0) continue;
                remaining--;
                e.from = camera;
                e.to = new Vec3(state.x, y, state.z);
                e.clear = visible.test(e);
                e.checked = generation;
                e.next = generation + (e.clear ? 3 : 24);
            }
            if (e.clear && e.inside(e.from, camera.x, camera.y, camera.z)
                    && e.inside(e.to, state.x, y, state.z)) {
                state.outlineColor = e.color;
                if (--limit == 0) break;
            }
        }
        resetFrame();
    }
}
