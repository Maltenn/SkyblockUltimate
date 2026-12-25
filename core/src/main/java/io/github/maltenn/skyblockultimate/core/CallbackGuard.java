package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.function.Consumer;

/**
 * Keeps the error of one feature's callback with that feature. The services apply it themselves:
 * features must all get the same service object, because they key what survives a warp by it
 * ({@code AcrossWarps}), so it cannot be wrapped per feature.
 */
public interface CallbackGuard {
    CallbackGuard NONE = new CallbackGuard() {
        @Override
        public <T> Consumer<? super T> guard(String during, Consumer<? super T> callback) {
            return callback;
        }
    };

    /** The callback to keep instead of {@code callback}, called while it is being registered. */
    <T> Consumer<? super T> guard(String during, Consumer<? super T> callback);

    /** The same for something that has an id: the words are only put together for an error. */
    default <T> Consumer<? super T> guard(String during, Id what, Consumer<? super T> callback) {
        return guard(during + what, callback);
    }
}
