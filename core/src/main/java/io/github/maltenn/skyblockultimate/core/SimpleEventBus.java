package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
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
    private static final Listener<?>[] NONE = new Listener<?>[0];
    private static final Comparator<Listener<?>> ORDER =
            Comparator.<Listener<?>, EventPriority>comparing(l -> l.priority).thenComparingLong(l -> l.sequence);

    private final ClientThread clientThread;
    private final ErrorSink errors;
    private final Map<Class<?>, Listener<?>[]> listeners = new HashMap<>();
    private long nextSequence;

    public SimpleEventBus(ClientThread clientThread, ErrorSink errors) {
        this.clientThread = Objects.requireNonNull(clientThread);
        this.errors = Objects.requireNonNull(errors);
    }

    public <E extends Event> Subscription subscribe(
            Id owner, Class<E> type, EventPriority priority, Consumer<? super E> handler) {
        clientThread.check("EventBus.subscribe");
        Listener<E> listener = new Listener<>(
                Objects.requireNonNull(owner), type, Objects.requireNonNull(priority),
                Objects.requireNonNull(handler), nextSequence++);
        Listener<?>[] old = listeners.getOrDefault(type, NONE);
        Listener<?>[] updated = Arrays.copyOf(old, old.length + 1);
        updated[old.length] = listener;
        Arrays.sort(updated, ORDER);
        listeners.put(type, updated);
        return () -> remove(listener);
    }

    private void remove(Listener<?> listener) {
        clientThread.check("Subscription.close");
        if (!listener.active) {
            return;
        }
        listener.active = false;
        Listener<?>[] old = listeners.getOrDefault(listener.type, NONE);
        Listener<?>[] updated = Arrays.stream(old).filter(l -> l != listener).toArray(Listener<?>[]::new);
        if (updated.length == 0) {
            listeners.remove(listener.type);
        } else {
            listeners.put(listener.type, updated);
        }
    }

    /** Delivers {@code event} to the current subscribers of its exact class. */
    public void post(Event event) {
        clientThread.check("EventBus.post");
        // The array is replaced, never mutated, so subscribing or closing during dispatch is safe.
        Listener<?>[] snapshot = listeners.get(event.getClass());
        if (snapshot == null) {
            return;
        }
        for (Listener<?> listener : snapshot) {
            if (listener.active) {
                listener.deliver(event, errors);
            }
        }
    }

    /** Whether anything listens for {@code type}; lets producers skip work nobody wants. */
    public boolean hasSubscribers(Class<? extends Event> type) {
        return listeners.containsKey(type);
    }

    private static final class Listener<E extends Event> {
        final Id owner;
        final Class<E> type;
        final EventPriority priority;
        final Consumer<? super E> handler;
        final long sequence;
        boolean active = true;

        Listener(Id owner, Class<E> type, EventPriority priority, Consumer<? super E> handler, long sequence) {
            this.owner = owner;
            this.type = type;
            this.priority = priority;
            this.handler = handler;
            this.sequence = sequence;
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
