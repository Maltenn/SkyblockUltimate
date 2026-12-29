package io.github.maltenn.skyblockultimate.core.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Puts every chunk the game loads into a {@link TerrainMap} once per visit, nearest first, and again when a block in it
 * changed. The client thread only copies; the work is done by the background worker.
 */
final class TerrainSurvey {
    /** Chunks copied per tick, looks per tick for one that was not taken yet, and copies that may wait. */
    static final int PER_TICK = 2, LOOKS = 48, WAITING = 24;
    /** Ticks before a chunk with changed blocks is read again, and between two rounds over all chunks. */
    static final int AGAIN = 20, REST = 40;
    private static final int FURTHEST = 24;
    /** Offsets, nearest first. */
    private static final List<int[]> AROUND = around();

    private final Executor io;
    private final Consumer<String> problems;
    private final Set<Integer> taken = new HashSet<>();
    private final Map<Integer, Long> changed = new HashMap<>();
    private final AtomicInteger waiting = new AtomicInteger();
    private TerrainSource source;
    private TerrainMap map;
    private int next, atX, atZ;
    private long ticks, rested;
    private volatile boolean failed;

    TerrainSurvey(Executor io, Consumer<String> problems) {
        this.io = io;
        this.problems = problems;
    }

    private static List<int[]> around() {
        var all = new ArrayList<int[]>();
        for (int x = -FURTHEST; x <= FURTHEST; x++) for (int z = -FURTHEST; z <= FURTHEST; z++) all.add(new int[] {x, z});
        all.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        return List.copyOf(all);
    }

    void setSource(TerrainSource next) { source = next; }

    /** Another island, or null to rest. Everything there is read again: it may have changed since. */
    void use(TerrainMap into) {
        map = into;
        taken.clear();
        changed.clear();
        next = 0;
        rested = 0;
    }

    boolean wanted() { return map != null && !failed; }

    /** A block now stands or is passed in another way. */
    void changed(int x, int z) {
        if (wanted() && taken.contains(TerrainMap.key(x, z))) changed.putIfAbsent(TerrainMap.key(x, z), ticks + AGAIN);
    }

    void tick() {
        ticks++;
        if (!wanted() || source == null || !source.available()) return;
        int left = PER_TICK;
        if (!changed.isEmpty()) {
            var due = changed.entrySet().iterator();
            while (due.hasNext() && left > 0) {
                var one = due.next();
                if (one.getValue() > ticks) continue;
                due.remove();
                take((one.getKey() >> 16) - TerrainMap.EDGE, (one.getKey() & 0xffff) - TerrainMap.EDGE);
                left--;
            }
        }
        if (source.chunkX() != atX || source.chunkZ() != atZ) {
            atX = source.chunkX();
            atZ = source.chunkZ();
            next = 0;
            rested = 0;
        }
        if (ticks < rested) return;
        int radius = Math.min(source.radius(), FURTHEST);
        for (int looks = LOOKS; looks > 0 && left > 0 && waiting.get() < WAITING; ) {
            if (next == AROUND.size()) {
                next = 0;
                rested = ticks + REST;
                return;
            }
            int[] offset = AROUND.get(next++);
            if (Math.max(Math.abs(offset[0]), Math.abs(offset[1])) > radius) continue;
            looks--;
            int x = atX + offset[0], z = atZ + offset[1];
            if (TerrainMap.fits(x, z) && !taken.contains(TerrainMap.key(x, z)) && take(x, z)) left--;
        }
    }

    private boolean take(int x, int z) {
        var copy = source.copy(x, z);
        if (copy == null) return false;
        taken.add(TerrainMap.key(x, z));
        int lowest = source.lowest();
        var into = map;
        waiting.incrementAndGet();
        io.execute(() -> {
            try {
                if (!failed) into.put(x, z, TerrainChunk.of(lowest, copy.get()));
            } catch (RuntimeException | LinkageError e) {
                failed = true;
                problems.accept("The ground could not be read, guide lines use known paths: " + e);
            } finally {
                waiting.decrementAndGet();
            }
        });
        return true;
    }
}
