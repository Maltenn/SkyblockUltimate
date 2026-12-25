package io.github.maltenn.skyblockultimate.features.garden;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** Millisecond timestamps in arrival order. Only crop hits enter this meter. */
final class BreakMeter {
    static final double CAP = 20.0; // One instant break per client tick at 20 ticks/s.
    static final long GHOST_MS = 1000;
    private record Position(long x, long y, long z) {}
    record Run(String crop, long blocks, double seconds, double bps, double peak, double purity) {}

    private final LinkedHashMap<Position, Long> recent = new LinkedHashMap<>();
    private final Map<String, Long> counts = new HashMap<>();
    // Circular deque with absolute indices. Each left edge advances once per hit for a fixed window.
    private static final int KEPT = 4096;
    private long[] times; // made with the first hit: every island change and every profile starts a meter
    private long blocks, first, last, tenStart, windowStart, ghosts;
    private long runPeak, sessionPeak;
    private boolean suspect;
    private String leader;

    boolean add(String crop, long x, long y, long z, long at) {
        return add(crop, x, y, z, at, false);
    }

    /**
     * @param fromServer the time is when the server's update arrived, so lag can bunch hits: the double
     *     counting check then looks at three seconds instead of one
     */
    boolean add(String crop, long x, long y, long z, long at, boolean fromServer) {
        Position position = new Position(x, y, z);
        // Breaking a cactus drops everything above it: a neighbour in the column gone within the ghost
        // time, in whatever order the updates come, belongs to the same hit.
        boolean falling = crop.equals("Cactus") && (recently(x, y - 1, z, at) || recently(x, y + 1, z, at));
        Long previous = recent.putLast(position, at);
        if (recent.size() > 64) recent.pollFirstEntry();
        if (previous != null && at - previous < GHOST_MS) {
            ghosts++;
            return false;
        }
        if (falling) return false; // the rest of the same hit, not a ghost
        if (blocks == 0) first = at;
        last = at;
        long count = counts.merge(crop, 1L, Long::sum);
        if (leader == null || count > counts.get(leader)) leader = crop;
        if (times == null) times = new long[KEPT];
        times[index(blocks++)] = at;
        if (fromServer ? tooMany(64, 3000, at) : tooMany(22, 1000, at)) suspect = true;
        // Retain the first full window even if no hit lands exactly on its right edge.
        tenStart = advance(tenStart, Math.max(first, at - 10_000));
        runPeak = Math.max(runPeak, blocks - tenStart);
        if (last - first >= 10_000) {
            sessionPeak = Math.max(sessionPeak, runPeak);
        }
        return true;
    }

    private boolean tooMany(int hits, long within, long at) {
        return blocks >= hits && at - times[index(blocks - hits)] <= within;
    }

    private boolean recently(long x, long y, long z, long at) {
        Long seen = recent.get(new Position(x, y, z));
        return seen != null && at - seen < GHOST_MS;
    }

    private int index(long i) {
        return (int) (i % KEPT);
    }

    private long advance(long left, long cutoff) {
        long oldest = Math.max(0, blocks - KEPT);
        left = Math.max(oldest, left);
        // A player can widen the current window mid-run.
        while (left > oldest && times[index(left - 1)] > cutoff) left--;
        while (left < blocks && times[index(left)] <= cutoff) left++;
        return left;
    }

    OptionalDouble current(long now, long windowMs) {
        long width = Math.min(windowMs, now - first);
        if (blocks == 0 || width < 1000) return OptionalDouble.empty();
        windowStart = advance(windowStart, now - width);
        long right = blocks;
        while (right > windowStart && times[index(right - 1)] > now) right--;
        return OptionalDouble.of((right - windowStart) * 1000.0 / width);
    }

    boolean expired(long now, long gap) { return blocks > 0 && now - last >= gap; }
    boolean overCap() { return suspect; }
    long ghosts() { return ghosts; }
    long runBlocks() { return blocks; }
    double runSeconds() { return (last - first) / 1000.0; }
    String runCrop() { return leader; }
    double runPurity() { return blocks == 0 ? 0 : (double) counts.get(leader) / blocks; }
    long missed() { return Math.max(0, Math.round(CAP * runSeconds() - blocks)); }
    double capPercent() { return Math.clamp(runBps().orElse(0) / CAP * 100, 0, 100); }

    OptionalDouble runBps() {
        return runSeconds() < 2 ? OptionalDouble.empty() : OptionalDouble.of((blocks - 1) / runSeconds());
    }

    OptionalDouble peak() {
        return sessionPeak == 0 ? OptionalDouble.empty() : OptionalDouble.of(sessionPeak / 10.0);
    }

    Optional<Run> snapshot() {
        return runSeconds() < 2 ? Optional.empty() : Optional.of(
                new Run(leader, blocks, runSeconds(), runBps().orElseThrow(),
                        runSeconds() >= 10 ? runPeak / 10.0 : 0, runPurity()));
    }

    Optional<Run> endRun() {
        Optional<Run> result = snapshot();
        blocks = first = last = tenStart = windowStart = runPeak = 0;
        leader = null;
        counts.clear();
        suspect = false;
        return result;
    }
}
