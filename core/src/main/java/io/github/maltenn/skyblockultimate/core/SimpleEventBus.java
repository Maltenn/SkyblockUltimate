package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Client-thread event bus.
 *
 * <p>Only active features are subscribed, so events never visit code that is switched off or out
 * of scope. Dispatch is one map lookup and an array walk, with no allocation. Handlers are matched
 * on the exact event class. A handler that throws is reported and the remaining handlers still
 * run.
 */
public final class SimpleEventBus {
    private final ClientThread clientThread;
    private final ErrorSink errors;
    private final Map<Class<?>, Listeners> listeners = new HashMap<>();

    public SimpleEventBus(ClientThread clientThread, ErrorSink errors) {
        this.clientThread = Objects.requireNonNull(clientThread);
        this.errors = Objects.requireNonNull(errors);
    }

    public <E extends Event> Subscription subscribe(
            Id owner, Class<E> type, EventPriority priority, Consumer<? super E> handler) {
        clientThread.check("EventBus.subscribe");
        Listener<E> listener = new Listener<>(
                Objects.requireNonNull(owner), type, Objects.requireNonNull(priority),
                Objects.requireNonNull(handler));
        listeners.computeIfAbsent(type, t -> new Listeners()).add(listener);
        return () -> remove(listener);
    }

    private void remove(Listener<?> listener) {
        clientThread.check("Subscription.close");
        if (!listener.active) {
            return;
        }
        listener.active = false;
        Listeners all = listeners.get(listener.type);
        all.remove(listener);
        if (all.list.isEmpty()) {
            listeners.remove(listener.type);
        }
    }

    /** Delivers {@code event} to the current subscribers of its exact class. */
    public void post(Event event) {
        clientThread.check("EventBus.post");
        Listeners all = listeners.get(event.getClass());
        if (all == null) {
            return;
        }
        for (Listener<?> listener : all.snapshot()) {
            if (listener.active) {
                listener.deliver(event, errors);
            }
        }
    }

    /** Whether anything listens for {@code type}; lets producers skip work nobody wants. */
    public boolean hasSubscribers(Class<? extends Event> type) {
        return listeners.containsKey(type);
    }

    /** How many listen for {@code type}. One more means that somebody waits for a first reading. */
    public int subscribers(Class<? extends Event> type) {
        Listeners all = listeners.get(type);
        return all == null ? 0 : all.list.size();
    }

    /** Everything subscribed to one class: by priority, then in the order it came. */
    private static final class Listeners {
        final List<Listener<?>> list = new ArrayList<>();
        /**
         * What {@link #post} walks, or {@code null} after a change. An island change makes hundreds at once. The
         * array is replaced, never mutated, so subscribing or closing during dispatch is safe.
         */
        private Listener<?>[] snapshot;

        void add(Listener<?> listener) {
            int at = list.size();
            while (at > 0 && list.get(at - 1).priority.compareTo(listener.priority) > 0) {
                at--;
            }
            list.add(at, listener);
            snapshot = null;
        }

        void remove(Listener<?> listener) {
            list.remove(listener);
            snapshot = null;
        }

        Listener<?>[] snapshot() {
            if (snapshot == null) {
                snapshot = list.toArray(Listener<?>[]::new);
            }
            return snapshot;
        }
    }

    private static final class Listener<E extends Event> {
        final Id owner;
        final Class<E> type;
        final EventPriority priority;
        final Consumer<? super E> handler;
        boolean active = true;

        Listener(Id owner, Class<E> type, EventPriority priority, Consumer<? super E> handler) {
            this.owner = owner;
            this.type = type;
            this.priority = priority;
            this.handler = handler;
        }

        void deliver(Event event, ErrorSink errors) {
            Id before = CostMeter.enter(owner);
            try {
                handler.accept(type.cast(event));
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(owner, "handling " + type.getSimpleName(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
    }
}
