package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;

/** Receives every exception that escapes feature code, attributed to the feature that threw it. */
@FunctionalInterface
public interface ErrorSink {
    void report(Id owner, String during, Throwable error);
}
