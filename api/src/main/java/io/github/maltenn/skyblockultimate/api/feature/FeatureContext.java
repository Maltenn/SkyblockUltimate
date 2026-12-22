package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import java.util.function.Consumer;

/**
 * Everything an active feature may use. Each resource obtained here belongs to the feature and is
 * released automatically when it deactivates, so a feature cannot leak a listener or a task.
 *
 * <p>Only the framework implements this interface.
 */
@Experimental
public interface FeatureContext {
    Id featureId();

    @Experimental
    default GameContext gameContext() { return GameContext.NOWHERE; }

    /** Subscribes to events of exactly {@code type} until the feature deactivates. */
    <E extends Event> Subscription on(Class<E> type, EventPriority priority, Consumer<? super E> handler);

    default <E extends Event> Subscription on(Class<E> type, Consumer<? super E> handler) {
        return on(type, EventPriority.NORMAL, handler);
    }

    /** A scheduler whose tasks are cancelled when the feature deactivates. */
    Scheduler scheduler();

    /**
     * Returns a service by its API interface.
     *
     * @throws IllegalStateException if no such service is available
     */
    <S> S service(Class<S> type);

    /** Hands a resource to the framework, which closes it when the feature deactivates. */
    <R extends AutoCloseable> R own(R resource);
}
