package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayDeque;
import java.util.random.RandomGenerator;

final class PracticePing {
    private record Pending(long due, Runnable apply) {}

    private final ArrayDeque<Pending> queue = new ArrayDeque<>();
    private final int ping;
    private final int jitter;
    private final RandomGenerator random;
    private long tick;

    PracticePing(int ping, int jitter, RandomGenerator random) {
        this.ping = ping;
        this.jitter = jitter;
        this.random = random;
    }

    void submit(Runnable click) {
        int delay = Math.ceilDiv(Math.max(0, ping + random.nextInt(-jitter, jitter + 1)), 50);
        if (delay == 0 && queue.isEmpty()) click.run();
        else queue.addLast(new Pending(tick + delay, click));
    }

    void tick() {
        tick++;
        while (!queue.isEmpty() && queue.getFirst().due <= tick) queue.removeFirst().apply.run();
    }

    void clear() { queue.clear(); }
}
