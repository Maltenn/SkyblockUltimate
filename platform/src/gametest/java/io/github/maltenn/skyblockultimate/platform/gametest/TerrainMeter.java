package io.github.maltenn.skyblockultimate.platform.gametest;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Map;
import java.util.TreeMap;

/** Calls, time and bytes of far terrain's entry points on the client thread. Written by the measuring mixins. */
public final class TerrainMeter {
    /** One entry point since the last {@link #reset}. */
    public static final class Line {
        public long calls, nanos, bytes, worst;
    }

    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final Map<String, Line> LINES = new TreeMap<>();
    private static Thread client;
    private static boolean on;
    private static String running;
    private static long began;
    private static long bytes;
    private static long tick;
    private static long worstTick;

    private TerrainMeter() {}

    /** On the client thread. */
    public static void reset() {
        client = Thread.currentThread();
        LINES.clear();
        tick = worstTick = 0;
        running = null;
        on = true;
    }

    public static Map<String, Line> stop() {
        on = false;
        return new TreeMap<>(LINES);
    }

    /** The most time all of it took between two ticks, in nanoseconds. */
    public static long worstTick() { return worstTick; }

    public static void run(String name, Runnable body) {
        begin(name);
        try {
            body.run();
        } finally {
            end(name);
        }
    }

    /** The outermost one counts, so nothing is counted twice. */
    public static void begin(String name) {
        if (!on || running != null || Thread.currentThread() != client) return;
        if (name.equals("tick")) {
            worstTick = Math.max(worstTick, tick);
            tick = 0;
        }
        running = name;
        bytes = THREADS.getCurrentThreadAllocatedBytes();
        began = System.nanoTime();
    }

    public static void end(String name) {
        if (!on || !name.equals(running) || Thread.currentThread() != client) return;
        long nanos = System.nanoTime() - began;
        long used = THREADS.getCurrentThreadAllocatedBytes() - bytes;
        var line = LINES.computeIfAbsent(name, ignored -> new Line());
        line.bytes += used;
        line.calls++;
        line.nanos += nanos;
        line.worst = Math.max(line.worst, nanos);
        if (!name.equals("build")) tick += nanos;
        running = null;
    }

    /** For calls too short to time one by one. */
    public static void count(String name) {
        if (on && Thread.currentThread() == client) LINES.computeIfAbsent(name, ignored -> new Line()).calls++;
    }
}
