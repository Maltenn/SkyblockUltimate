package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Tick-driven scheduler for the client thread. The platform calls {@link #tick()} once per client
 * tick. Each feature gets its own view through {@link #scopedTo(Id)} so that failures are
 * attributed to it.
 */
public final class TickScheduler {
    private final ClientThread clientThread;
    private final ErrorSink errors;
    private final List<Task> tasks = new ArrayList<>();
    private final List<Task> added = new ArrayList<>();
    private long now;

    public TickScheduler(ClientThread clientThread, ErrorSink errors) {
        this.clientThread = Objects.requireNonNull(clientThread);
        this.errors = Objects.requireNonNull(errors);
    }

    public Scheduler scopedTo(Id owner) {
        Objects.requireNonNull(owner);
        return new Scheduler() {
            @Override
            public Subscription after(int delayTicks, Runnable task) {
                return add(owner, delayTicks, 0, task);
            }

            @Override
            public Subscription every(int periodTicks, Runnable task) {
                return add(owner, periodTicks, periodTicks, task);
            }
        };
    }

    private Subscription add(Id owner, int delay, int period, Runnable runnable) {
        clientThread.check("Scheduler");
        if (delay < 1) {
            throw new IllegalArgumentException("ticks must be at least 1, was " + delay);
        }
        Task task = new Task(owner, Objects.requireNonNull(runnable), now + delay, period);
        added.add(task);
        return () -> task.cancelled = true;
    }

    /** Advances time by one tick and runs everything that is due. */
    public void tick() {
        clientThread.check("Scheduler.tick");
        now++;
        tasks.addAll(added);
        added.clear();
        // Index loop: tasks scheduled while running go to 'added' and start on a later tick.
        for (int i = 0; i < tasks.size(); i++) {
            Task task = tasks.get(i);
            if (!task.cancelled && task.dueAt <= now) {
                Id before = CostMeter.enter(task.owner);
                try {
                    task.runnable.run();
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    errors.report(task.owner, "scheduled task", e);
                } finally {
                    CostMeter.leave(before);
                }
                if (task.period > 0) {
                    task.dueAt = now + task.period;
                } else {
                    task.cancelled = true;
                }
            }
        }
        tasks.removeIf(task -> task.cancelled);
    }

    /** Number of tasks waiting, for diagnostics and tests. */
    public int pending() {
        return (int) (tasks.stream().filter(t -> !t.cancelled).count()
                + added.stream().filter(t -> !t.cancelled).count());
    }

    private static final class Task {
        final Id owner;
        final Runnable runnable;
        final int period;
        long dueAt;
        boolean cancelled;

        Task(Id owner, Runnable runnable, long dueAt, int period) {
            this.owner = owner;
            this.runnable = runnable;
            this.dueAt = dueAt;
            this.period = period;
        }
    }
}
