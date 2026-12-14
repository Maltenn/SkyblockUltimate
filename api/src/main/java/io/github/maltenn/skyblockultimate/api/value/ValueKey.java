package io.github.maltenn.skyblockultimate.api.value;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * Names one published piece of state, for example {@code skyblock.purse}. Custom HUD widgets,
 * rules, conditions and packs refer to values by this id (docs/architecture.md section 8.1).
 *
 * @param type the value's type; values are immutable (numbers, strings, booleans, records)
 */
@Experimental
public record ValueKey<T>(Id id, Class<T> type) {
    public ValueKey {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
    }

    public static <T> ValueKey<T> of(String id, Class<T> type) {
        return new ValueKey<>(Id.of(id), type);
    }
}
