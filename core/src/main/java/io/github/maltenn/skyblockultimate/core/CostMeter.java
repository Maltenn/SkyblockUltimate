package io.github.maltenn.skyblockultimate.core;

import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.api.Id;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Splits the client thread's time and memory over the features it was spent on, while it runs.
 *
 * <p>The places that call feature code (the event bus, the scheduler, the chat dispatcher, HUD cards
 * and item marks) name the owner with {@link #enter} and {@link #leave}. When one feature sets off
 * another, each is charged for its own part. Off, a call costs one read of a field.
 *
 * <p>{@code /sbu cost} shows it in the game; the benchmark and its budget test use it too
 * (docs/own-cost.md).
 */
public final class CostMeter {
    /** What one owner cost. */
    public record Cost(Id owner, long calls, long nanos, long bytes) {
    }

    private static CostMeter running;

    private final Thread thread = Thread.currentThread();
    private final LongSupplier clock;
    private final LongSupplier memory;
    private final Map<String, Map<Id, Sum>> work = new HashMap<>();
    private Map<Id, Sum> sums = new HashMap<>();
    private Id owner;
    private long nanosAt;
    private long bytesAt;

    private static final class Sum {
        private long calls;
        private long nanos;
        private long bytes;
    }

    CostMeter(LongSupplier clock, LongSupplier memory) {
        this.clock = clock;
        this.memory = memory;
        work.put("", sums);
        nanosAt = clock.getAsLong();
        bytesAt = memory.getAsLong();
    }

    /** Starts measuring the calling thread, which must be the client thread; replaces a running meter. */
    public static CostMeter start() {
        return start(new CostMeter(System::nanoTime, allocated()));
    }

    static CostMeter start(CostMeter meter) {
        running = meter;
        return meter;
    }

    public static void stop() {
        running = null;
    }

    /** Stops {@code meter}; {@code false} when another one has taken its place. */
    public static boolean stop(CostMeter meter) {
        if (running != meter) {
            return false;
        }
        running = null;
        return true;
    }

    /** From here on the time is {@code owner}'s; hand the answer to {@link #leave} in a {@code finally}. */
    public static Id enter(Id owner) {
        CostMeter meter = running;
        return meter == null ? null : meter.change(owner, true);
    }

    /** Ends what {@link #enter} began. */
    public static void leave(Id before) {
        CostMeter meter = running;
        if (meter != null) {
            meter.change(before, false);
        }
    }

    private Id change(Id next, boolean call) {
        if (Thread.currentThread() != thread) {
            return null;
        }
        long nanos = clock.getAsLong();
        long bytes = memory.getAsLong();
        Id before = owner;
        if (before != null) {
            Sum sum = sum(before);
            sum.nanos += nanos - nanosAt;
            sum.bytes += bytes - bytesAt;
        }
        owner = next;
        if (call) {
            sum(next).calls++;
        }
        // Read again, so the meter's own bookkeeping is on nobody's bill.
        nanosAt = clock.getAsLong();
        bytesAt = memory.getAsLong();
        return before;
    }

    private Sum sum(Id id) {
        Sum sum = sums.get(id);
        if (sum == null) {
            sum = new Sum();
            sums.put(id, sum);
        }
        return sum;
    }

    /** What follows is counted under {@code label}, for example the kind of fact; {@code ""} at first. */
    public void work(String label) {
        sums = work.computeIfAbsent(label, l -> new HashMap<>());
    }

    /** The owners of the work {@code label}, the costliest in time first. */
    public List<Cost> costs(String label) {
        List<Cost> out = new ArrayList<>();
        work.getOrDefault(label, Map.of()).forEach((id, sum) -> out.add(new Cost(id, sum.calls, sum.nanos, sum.bytes)));
        out.sort((a, b) -> Long.compare(b.nanos(), a.nanos()));
        return out;
    }

    private static LongSupplier allocated() {
        return ManagementFactory.getThreadMXBean() instanceof ThreadMXBean bean && bean.isThreadAllocatedMemorySupported()
                ? bean::getCurrentThreadAllocatedBytes : () -> 0;
    }
}
