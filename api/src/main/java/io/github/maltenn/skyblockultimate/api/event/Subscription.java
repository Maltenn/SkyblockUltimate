package io.github.maltenn.skyblockultimate.api.event;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** A handle to something that was registered and can be released. Closing twice is harmless. */
@Experimental
@FunctionalInterface
public interface Subscription extends AutoCloseable {
    @Override
    void close();
}
