package io.github.maltenn.skyblockultimate.api.setting;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.function.Consumer;

/**
 * Reads and changes settings. Obtain it with {@code context.service(Settings.class)}.
 *
 * <p>Read the value when it is needed instead of copying it into a field, or use
 * {@link #onChange} (and hand the subscription to {@code context.own(...)}).
 */
@Experimental
public interface Settings {
    /** The value that applies right now. Never null. */
    <T> T get(Setting<T> setting);

    /**
     * Stores the user's choice.
     *
     * @throws IllegalArgumentException if the value is not valid for the setting
     */
    <T> void set(Setting<T> setting, T value);

    /** Forgets the user's choice so that {@link #presetValue} applies again. */
    void reset(Setting<?> setting);

    /** What the setting is at when the user changes nothing: what their preset says, else its default. */
    default <T> T presetValue(Setting<T> setting) {
        return setting.defaultValue();
    }

    /** Whether the user has it at something else than their preset does. */
    default boolean isChanged(Setting<?> setting) {
        return !get(setting).equals(presetValue(setting));
    }

    /** Calls {@code listener} with the new effective value whenever it changes. */
    <T> Subscription onChange(Setting<T> setting, Consumer<? super T> listener);
}
