package io.github.maltenn.skyblockultimate.domain.state;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The values one domain reader publishes. A value is published the first time it is known and
 * withdrawn by {@link #withdrawAll()} when the player leaves SkyBlock, so the value list shows only
 * what the game currently provides.
 */
public final class PublishedValues {
    private final Values values;
    private final Map<ValueKey<?>, ValuePublisher<?>> publishers = new LinkedHashMap<>();

    public PublishedValues(Values values) {
        this.values = Objects.requireNonNull(values);
    }

    /** Sets the value when present; an absent reading leaves the last value in place. */
    public <T> void setIfPresent(ValueKey<T> key, Optional<T> value) {
        value.ifPresent(v -> set(key, v));
    }

    public <T> void set(ValueKey<T> key, T value) {
        publisher(key).set(value);
    }

    /** Whether this reader has published the value since the last withdrawal. */
    public boolean isPublished(ValueKey<?> key) {
        return publishers.containsKey(key);
    }

    /** Marks the value unknown, keeping it published. */
    public void clear(ValueKey<?> key) {
        ValuePublisher<?> publisher = publishers.get(key);
        if (publisher != null) {
            publisher.clear();
        }
    }

    /** Stops publishing one reading until it is seen again. */
    public void withdraw(ValueKey<?> key) {
        ValuePublisher<?> publisher = publishers.remove(key);
        if (publisher != null) {
            publisher.close();
        }
    }

    /** Withdraws every value this reader published. */
    public void withdrawAll() {
        publishers.values().forEach(ValuePublisher::close);
        publishers.clear();
    }

    @SuppressWarnings("unchecked")
    private <T> ValuePublisher<T> publisher(ValueKey<T> key) {
        ValuePublisher<?> known = publishers.get(key);
        if (known == null) {
            known = values.publish(key);
            publishers.put(key, known);
        }
        return (ValuePublisher<T>) known;
    }
}
