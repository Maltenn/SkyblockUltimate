package io.github.maltenn.skyblockultimate.platform;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * How fast this machine plays. A test that waits in ticks and looks at something the mod times in seconds asks here how
 * long "just now" may be: 200 ms are four ticks on a PC and less than one on a busy machine without a graphics card.
 */
final class Pace {
    private static final long[] TICKS = new long[8];
    private static volatile long longestMs;
    private static long last;
    private static int next;

    private Pace() {
    }

    static void watch() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            long now = System.nanoTime();
            TICKS[next++ % TICKS.length] = last == 0 ? 0 : now - last;
            last = now;
            long longest = 0;
            for (long tick : TICKS) {
                longest = Math.max(longest, tick);
            }
            longestMs = longest / 1_000_000;
        });
    }

    /** {@code ms}, or three ticks of this machine when that is longer. */
    static long recent(long ms) {
        return Math.max(ms, 3 * longestMs);
    }
}
