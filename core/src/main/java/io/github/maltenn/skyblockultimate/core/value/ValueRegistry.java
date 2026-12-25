package io.github.maltenn.skyblockultimate.core.value;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.CallbackGuard;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/** Client-thread implementation of {@link Values}. */
public final class ValueRegistry implements Values {
    private final ClientThread clientThread;
    private final Map<Id, Slot<?>> slots = new HashMap<>();
    private final Map<Id, List<Consumer<? super Optional<Object>>>> byId = new HashMap<>();
    private CallbackGuard guard = CallbackGuard.NONE;

    public ValueRegistry(ClientThread clientThread) {
        this.clientThread = Objects.requireNonNull(clientThread);
    }

    /** Set once at startup, before features register callbacks. */
    public void guardWith(CallbackGuard value) {
        guard = Objects.requireNonNull(value);
    }

    @Override
    public <T> ValuePublisher<T> publish(ValueKey<T> key) {
        clientThread.check("Values.publish");
        Slot<T> slot = slot(key);
        if (slot.published) {
            throw new IllegalStateException("value " + key.id() + " is already published");
        }
        slot.published = true;
        return new ValuePublisher<>() {
            private boolean open = true;

            @Override
            public void set(T value) {
                requireOpen();
                slot.update(key.type().cast(Objects.requireNonNull(value)));
            }

            @Override
            public void clear() {
                requireOpen();
                slot.update(null);
            }

            @Override
            public void close() {
                clientThread.check("ValuePublisher.close");
                if (open) {
                    open = false;
                    slot.published = false;
                    slot.update(null);
                    dropIfUnused(slot);
                }
            }

            private void requireOpen() {
                clientThread.check("ValuePublisher");
                if (!open) {
                    throw new IllegalStateException("value " + key.id() + " was withdrawn");
                }
            }
        };
    }

    @Override
    public <T> Optional<T> get(ValueKey<T> key) {
        Slot<?> slot = slots.get(key.id());
        if (slot == null || slot.current == null || !key.type().isInstance(slot.current)) {
            return Optional.empty();
        }
        return Optional.of(key.type().cast(slot.current));
    }

    @Override
    public Optional<Object> get(Id id) {
        Slot<?> slot = slots.get(id);
        return slot == null ? Optional.empty() : Optional.ofNullable(slot.current);
    }

    @Override
    public <T> Subscription observe(ValueKey<T> key, Consumer<Optional<T>> observer) {
        clientThread.check("Values.observe");
        Objects.requireNonNull(observer);
        Slot<T> slot = slot(key);
        Consumer<? super Optional<T>> guarded = guard.guard("observing ", key.id(), observer);
        slot.add(guarded);
        return () -> {
            clientThread.check("Subscription.close");
            if (slot.remove(guarded)) {
                dropIfUnused(slot);
            }
        };
    }

    @Override
    public Subscription observe(Id id, Consumer<Optional<Object>> observer) {
        clientThread.check("Values.observe");
        Objects.requireNonNull(id);
        Objects.requireNonNull(observer);
        Consumer<? super Optional<Object>> guarded = guard.guard("observing ", id, observer);
        List<Consumer<? super Optional<Object>>> list = byId.computeIfAbsent(id, i -> new ArrayList<>());
        list.add(guarded);
        return () -> {
            clientThread.check("Subscription.close");
            if (list.remove(guarded) && list.isEmpty()) {
                byId.remove(id, list);
            }
        };
    }

    @Override
    public Set<Id> published() {
        Set<Id> ids = new TreeSet<>();
        slots.forEach((id, slot) -> {
            if (slot.published) {
                ids.add(id);
            }
        });
        return ids;
    }

    private <T> Slot<T> slot(ValueKey<T> key) {
        Slot<?> existing = slots.get(key.id());
        if (existing == null) {
            Slot<T> created = new Slot<>(key);
            slots.put(key.id(), created);
            return created;
        }
        if (existing.key.type() != key.type()) {
            throw new IllegalArgumentException("value " + key.id() + " is used with two types: "
                    + existing.key.type().getSimpleName() + " and " + key.type().getSimpleName());
        }
        @SuppressWarnings("unchecked") // same id and same type token
        Slot<T> typed = (Slot<T>) existing;
        return typed;
    }

    private void dropIfUnused(Slot<?> slot) {
        if (!slot.published && slot.observers.isEmpty()) {
            slots.remove(slot.key.id());
        }
    }

    private final class Slot<T> {
        final ValueKey<T> key;
        /** Small at first: most of the 2,000 values of an island have one observer or none. */
        final List<Consumer<? super Optional<T>>> observers = new ArrayList<>(0);
        /** The observers as {@link #update} walks them, or {@code null} after a change. Replaced, never mutated. */
        private List<Consumer<? super Optional<T>>> snapshot;
        T current;
        boolean published;

        Slot(ValueKey<T> key) {
            this.key = key;
        }

        void add(Consumer<? super Optional<T>> observer) {
            observers.add(observer);
            snapshot = null;
        }

        boolean remove(Consumer<? super Optional<T>> observer) {
            snapshot = null;
            return observers.remove(observer);
        }

        void update(T value) {
            if (Objects.equals(current, value)) {
                return;
            }
            current = value;
            if (!observers.isEmpty()) {
                if (snapshot == null) {
                    snapshot = List.copyOf(observers);
                }
                Optional<T> now = Optional.ofNullable(value);
                for (Consumer<? super Optional<T>> observer : snapshot) {
                    observer.accept(now);
                }
            }
            List<Consumer<? super Optional<Object>>> untyped = byId.get(key.id());
            if (untyped != null) {
                Optional<Object> any = Optional.ofNullable(value);
                for (Consumer<? super Optional<Object>> observer : List.copyOf(untyped)) {
                    observer.accept(any);
                }
            }
        }
    }
}
