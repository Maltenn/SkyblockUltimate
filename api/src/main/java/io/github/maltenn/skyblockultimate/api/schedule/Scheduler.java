package io.github.maltenn.skyblockultimate.api.schedule;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Runs work later on the client thread, measured in client ticks (20 per second).
 *
 * <p>There is no general "every tick" event. A feature that needs periodic work asks for the
 * slowest interval that does the job.
 */
@Experimental
public interface Scheduler {
    /** Runs {@code task} once after {@code delayTicks} (at least 1) ticks. */
    Subscription after(int delayTicks, Runnable task);

    /** Runs {@code task} every {@code periodTicks} (at least 1) ticks until closed. */
    Subscription every(int periodTicks, Runnable task);
}
