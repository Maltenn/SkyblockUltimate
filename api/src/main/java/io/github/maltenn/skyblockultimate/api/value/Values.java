package io.github.maltenn.skyblockultimate.api.value;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Registry of every published piece of state: the first of the three customization registries
 * (values, triggers, actions). Anything a built-in feature can show, a user-made widget or rule
 * can read from here too.
 */
@Experimental
public interface Values extends ValueReader {
    /**
     * Starts providing a value. Hand the result to {@code context.own(...)}.
     *
     * @throws IllegalStateException if the id is already being published
     */
    <T> ValuePublisher<T> publish(ValueKey<T> key);

    /** The current value, or empty while unknown or not published. */
    @Override
    <T> Optional<T> get(ValueKey<T> key);

    /** The current value by id alone, for templates and rules that only know the name. */
    Optional<Object> get(Id id);

    /**
     * Calls {@code observer} whenever the value changes, with empty when it becomes unknown.
     * Observing an id nobody publishes yet is allowed.
     */
    <T> Subscription observe(ValueKey<T> key, Consumer<Optional<T>> observer);

    /** Like {@link #observe(ValueKey, Consumer)}, by id and whatever the value's type. */
    Subscription observe(Id id, Consumer<Optional<Object>> observer);

    /** Ids currently published, for the editor's value picker. */
    Set<Id> published();
}
