package io.github.maltenn.skyblockultimate.api.value;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * The owner's handle to a published value. Closing it withdraws the value, which then reads as
 * absent, for example when the feature or domain parser providing it deactivates.
 */
@Experimental
public interface ValuePublisher<T> extends Subscription {
    /** Sets the current value. Observers are told only if it differs from the previous one. */
    void set(T value);

    /** Marks the value as currently unknown. */
    void clear();
}
