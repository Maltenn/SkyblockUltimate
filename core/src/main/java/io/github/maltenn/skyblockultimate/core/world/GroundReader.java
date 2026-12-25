package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Reads boxes of ground one section of 16 x 16 x 16 blocks at a time. */
public final class GroundReader implements GroundBlocks {
    /** Sections with blocks in them per tick, over all boxes. */
    static final int PER_TICK = 4;
    /** Ticks between looks at chunks that were not loaded. */
    static final int RETRY = 20;

    public enum Section { UNLOADED, EMPTY, READ }

    /** The loaded world. */
    public interface Source {
        boolean available();

        /** Fills {@code into} with x fastest, then z, then y, unless the section is empty or not loaded. */
        Section read(int sectionX, int sectionY, int sectionZ, byte[] into);
    }

    private final List<Area> areas = new ArrayList<>();
    private final byte[] buffer = new byte[4096];
    private Source source;

    public void setSource(Source source) { this.source = Objects.requireNonNull(source); }

    @Override
    public boolean available() { return source != null && source.available(); }

    /** Whether changes are of use to anybody. */
    public boolean reading() { return !areas.isEmpty(); }

    @Override
    public Ground read(Vec3 min, Vec3 max) {
        long x = (long) (max.x() - min.x()) + 1, y = (long) (max.y() - min.y()) + 1, z = (long) (max.z() - min.z()) + 1;
        if (!available() || Math.min(x, Math.min(y, z)) < 1 || Math.max(x, Math.max(y, z)) > SIDE || x * y * z > BLOCKS) return Ground.NONE;
        var area = new Area((int) min.x(), (int) min.y(), (int) min.z(), (int) x, (int) y, (int) z);
        areas.add(area);
        return area;
    }

    /** Once per client tick. */
    public void tick() {
        if (areas.isEmpty()) return;
        if (!available()) {
            areas.forEach(Area::forget);
            return;
        }
        int left = PER_TICK;
        for (var area : areas) left = area.step(left);
    }

    /** The world is another one. */
    public void reset() { areas.forEach(Area::forget); }

    /** Reads every box once more, for a world whose changes are not heard. What is as before changes no version. */
    public void again() { areas.forEach(Area::again); }

    /** The server changed one block. */
    public void changed(int x, int y, int z, int height) {
        for (var area : areas) area.set(x, y, z, (byte) height);
    }

    private final class Area implements Ground {
        private final int x0, y0, z0, sx, sy, sz;
        private final byte[] heights;
        private final ArrayDeque<int[]> open = new ArrayDeque<>();
        private final List<int[]> missing = new ArrayList<>();
        private int sections;
        private int version = 1, wait;
        private boolean ready;

        Area(int x0, int y0, int z0, int sx, int sy, int sz) {
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            heights = new byte[sx * sy * sz];
            forget();
        }

        void forget() {
            Arrays.fill(heights, (byte) UNKNOWN);
            open.clear();
            missing.clear();
            version++;
            ready = false;
            sections();
        }

        void again() {
            if (!open.isEmpty()) return;
            missing.clear();
            sections();
        }

        private void sections() {
            for (int x = x0 >> 4; x <= x0 + sx - 1 >> 4; x++)
                for (int z = z0 >> 4; z <= z0 + sz - 1 >> 4; z++)
                    for (int y = y0 >> 4; y <= y0 + sy - 1 >> 4; y++) open.add(new int[] {x, y, z});
            sections = open.size();
        }

        int step(int left) {
            if (open.isEmpty() && !missing.isEmpty() && ++wait >= RETRY) {
                wait = 0;
                open.addAll(missing);
                missing.clear();
            }
            while (left > 0 && !open.isEmpty()) {
                var at = open.poll();
                switch (source.read(at[0], at[1], at[2], buffer)) {
                    case UNLOADED -> {
                        missing.add(at);
                        ready |= open.isEmpty() && missing.size() < sections;
                        continue;
                    }
                    case EMPTY -> Arrays.fill(buffer, (byte) FREE);
                    case READ -> left--;
                }
                if (copy(at[0] << 4, at[1] << 4, at[2] << 4)) version++;
                ready |= open.isEmpty();
            }
            return left;
        }

        /** @return whether anything is different */
        private boolean copy(int x, int y, int z) {
            int from = Math.max(x, x0), length = Math.min(x + 16, x0 + sx) - from;
            boolean changed = false;
            for (int j = Math.max(y, y0); j < Math.min(y + 16, y0 + sy); j++) {
                for (int k = Math.max(z, z0); k < Math.min(z + 16, z0 + sz); k++) {
                    int read = from - x + 16 * (k - z + 16 * (j - y)), kept = index(from, j, k);
                    if (!changed && Arrays.equals(buffer, read, read + length, heights, kept, kept + length)) continue;
                    changed = true;
                    System.arraycopy(buffer, read, heights, kept, length);
                }
            }
            return changed;
        }

        private int index(int x, int y, int z) { return x - x0 + sx * (z - z0 + sz * (y - y0)); }

        private boolean inside(int x, int y, int z) {
            return x >= x0 && x < x0 + sx && y >= y0 && y < y0 + sy && z >= z0 && z < z0 + sz;
        }

        void set(int x, int y, int z, byte height) {
            if (!inside(x, y, z)) return;
            int at = index(x, y, z);
            // A part that is still to be read will hold the change by then.
            if (heights[at] == height || heights[at] == UNKNOWN) return;
            heights[at] = height;
            version++;
        }

        @Override public boolean ready() { return ready; }
        @Override public int version() { return version; }
        @Override public int at(int x, int y, int z) { return inside(x, y, z) ? heights[index(x, y, z)] : UNKNOWN; }
        @Override public void close() { areas.remove(this); }
    }
}
