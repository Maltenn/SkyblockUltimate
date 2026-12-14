package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * Hands facts from any thread (the network thread, for Hypixel Mod API packets) to the client
 * thread, which drains the queue once per tick. This is the only way captured data crosses threads
 * (docs/architecture.md section 6).
 */
public final class FactQueue {
    /** A flood guard: beyond this many waiting facts, new ones are dropped and counted. */
    public static final int CAPACITY = 10_000;

    private final Queue<Fact> facts = new ConcurrentLinkedQueue<>();
    private volatile int dropped;

    /** Callable from any thread. */
    public void offer(Fact fact) {
        Objects.requireNonNull(fact);
        if (facts.size() >= CAPACITY) {
            dropped++;
            return;
        }
        facts.add(fact);
    }

    /** Called on the client thread: passes every waiting fact to {@code sink}, oldest first. */
    public void drain(Consumer<? super Fact> sink) {
        Fact fact;
        while ((fact = facts.poll()) != null) {
            sink.accept(fact);
        }
    }

    /** Facts dropped because the queue was full, for the debug report. */
    public int dropped() {
        return dropped;
    }
}
