package io.github.maltenn.skyblockultimate.core.render;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One worker, one replaceable waiting slot. Ticket order follows key presses, not disk completion. */
public final class ScreenshotQueue implements AutoCloseable {
    @FunctionalInterface
    public interface Sink {
        /** False means busy. Exceptions are permanent for this picture. */
        boolean copy(Path file) throws Exception;
    }

    private record Job(long ticket, Path file, CompletableFuture<Boolean> result) {}

    private final Sink sink;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("sbu-screenshot").factory());
    private long latest;
    private Job pending;
    private boolean running;
    private boolean closed;

    public ScreenshotQueue(Sink sink) {
        this.sink = sink;
    }

    public synchronized long begin() {
        return ++latest;
    }

    public CompletableFuture<Boolean> saved(long ticket, Path file) {
        var result = new CompletableFuture<Boolean>();
        Job displaced;
        synchronized (this) {
            if (closed || ticket != latest) return CompletableFuture.completedFuture(false);
            displaced = pending;
            pending = new Job(ticket, file, result);
            if (!running) {
                running = true;
                worker.execute(this::drain);
            }
        }
        if (displaced != null) displaced.result.complete(false);
        return result;
    }

    private synchronized Job take() {
        Job next = pending;
        pending = null;
        running = next != null;
        return next;
    }

    private void drain() {
        for (Job job; (job = take()) != null;) {
            job.result.complete(copy(job));
        }
    }

    private synchronized boolean current(Job job) {
        return !closed && latest == job.ticket;
    }

    private boolean copy(Job job) {
        try {
            for (int attempt = 0; attempt < 4; attempt++) {
                if (attempt > 0) Thread.sleep(40L * attempt);
                if (!current(job)) break;
                if (sink.copy(job.file)) return true;
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Throwable failure) {
            // Any error at all, also out of memory on a huge picture: an answer that never came would swallow
            // the game's own "saved" line and every later one. No paths or exception messages in chat.
        }
        return false;
    }

    @Override public void close() {
        Job waiting;
        synchronized (this) {
            closed = true;
            waiting = pending;
            pending = null;
        }
        worker.shutdownNow();
        if (waiting != null) waiting.result.complete(false);
    }
}
