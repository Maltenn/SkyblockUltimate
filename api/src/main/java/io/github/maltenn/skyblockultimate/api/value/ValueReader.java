package io.github.maltenn.skyblockultimate.api.value;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/**
 * Read access to values. HUD widgets get one when they build their content; it records which
 * values were read so the widget is rebuilt only when one of those changes, and in the HUD editor
 * it answers with preview values instead.
 */
@Experimental
@FunctionalInterface
public interface ValueReader {
    /** The current value, or empty while unknown. */
    <T> Optional<T> get(ValueKey<T> key);

    /**
     * The current value by id alone, whatever its type, for templates and rules that only know the
     * name. Readers that cannot look values up by id return empty.
     */
    default Optional<Object> get(io.github.maltenn.skyblockultimate.api.Id id) {
        return Optional.empty();
    }
}
