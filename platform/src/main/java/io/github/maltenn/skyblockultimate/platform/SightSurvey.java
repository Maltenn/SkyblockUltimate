package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.SightedBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Goes round the chunks in range, nearest first, a few per tick, and tests a few of the matches found
 * for a clear line from the eyes. Matches without one stay in here.
 */
final class SightSurvey implements VisibleBlocks.Survey {
    static final int CHUNKS_PER_TICK = 2;
    static final int RAYS_PER_TICK = 8;
    static final int MAX_FOUND = 2048;
    static final int MAX_SIGHTED = 256;

    interface World {
        /** Adds the integer corners of every match in this chunk between two heights. False when it is not loaded. */
        boolean find(int chunkX, int chunkZ, int minY, int maxY, List<Vec3> into);

        /** The match at this corner now, or null when it is something else. */
        SightedBlock at(Vec3 corner);

        boolean loaded(int chunkX, int chunkZ);

        /** Whether nothing stands between the eyes and this block. */
        boolean clear(Vec3 corner);
    }

    private record Column(int x, int z, double distance) {}

    private final World world;
    private final int range;
    private final Runnable closed;
    private final ArrayDeque<Column> route = new ArrayDeque<>();
    private final ArrayDeque<Vec3> queue = new ArrayDeque<>();
    private final Set<Vec3> found = new HashSet<>();
    private final Map<Vec3, SightedBlock> sighted = new LinkedHashMap<>();
    private final Map<Vec3, Integer> seenAt = new HashMap<>();
    private int tick;
    private final List<Vec3> buffer = new ArrayList<>();
    private List<SightedBlock> snapshot = List.of();
    private boolean changed;

    SightSurvey(World world, int range, Runnable closed) {
        this.world = world;
        this.range = Math.clamp(range, 16, 160);
        this.closed = closed;
    }

    @Override public List<SightedBlock> sighted() { return snapshot; }

    @Override
    public OptionalInt age(Vec3 corner) {
        Integer at = seenAt.get(corner);
        return at == null ? OptionalInt.empty() : OptionalInt.of(tick - at);
    }

    @Override
    public void close() {
        reset();
        closed.run();
    }

    void reset() {
        route.clear();
        queue.clear();
        found.clear();
        sighted.clear();
        seenAt.clear();
        snapshot = List.of();
        changed = false;
    }

    void tick(Vec3 eye) {
        tick++;
        if (route.isEmpty()) plan(eye);
        for (int i = 0; i < CHUNKS_PER_TICK && !route.isEmpty(); i++) {
            var column = route.poll();
            buffer.clear();
            if (!world.find(column.x, column.z, (int) Math.floor(eye.y()) - range, (int) Math.floor(eye.y()) + range, buffer)) continue;
            for (Vec3 corner : buffer) {
                // New finds go first, so a plant that comes into view does not wait for a full round.
                if (found.size() < MAX_FOUND && found.add(corner)) queue.addFirst(corner);
            }
        }
        int rays = 0;
        for (int i = queue.size(); i > 0 && rays < RAYS_PER_TICK; i--) {
            Vec3 corner = queue.poll();
            double distance = corner.add(.5, .5, .5).distanceTo(eye);
            if (distance > range || !world.loaded((int) corner.x() >> 4, (int) corner.z() >> 4)) {
                // Far ones are found again on the next round, and a last seen state outlives an unloaded chunk.
                if (distance > range + 16) {
                    forget(corner);
                } else queue.addLast(corner);
                continue;
            }
            rays++;
            if (!world.clear(corner)) {
                queue.addLast(corner);
                continue;
            }
            var now = world.at(corner);
            if (now == null) {
                forget(corner);
                continue;
            }
            queue.addLast(corner);
            if (sighted.size() < MAX_SIGHTED || sighted.containsKey(corner)) {
                changed |= !now.equals(sighted.put(corner, now));
                seenAt.put(corner, tick);
            }
        }
        if (changed) {
            snapshot = List.copyOf(sighted.values());
            changed = false;
        }
    }

    private void forget(Vec3 corner) {
        found.remove(corner);
        seenAt.remove(corner);
        changed |= sighted.remove(corner) != null;
    }

    private void plan(Vec3 eye) {
        int reach = (range >> 4) + 1;
        int cx = (int) Math.floor(eye.x()) >> 4, cz = (int) Math.floor(eye.z()) >> 4;
        var columns = new ArrayList<Column>();
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double dx = Math.max(0, Math.abs((x << 4) + 8 - eye.x()) - 8);
                double dz = Math.max(0, Math.abs((z << 4) + 8 - eye.z()) - 8);
                double distance = Math.hypot(dx, dz);
                if (distance <= range) columns.add(new Column(x, z, distance));
            }
        }
        columns.sort(Comparator.comparingDouble(Column::distance));
        route.addAll(columns);
    }
}
