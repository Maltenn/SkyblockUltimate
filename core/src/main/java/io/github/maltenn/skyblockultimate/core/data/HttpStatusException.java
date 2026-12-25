package io.github.maltenn.skyblockultimate.core.data;

import java.io.IOException;
import java.time.Duration;

/** The server answered, but not with the file. */
public final class HttpStatusException extends IOException {
    private static final long serialVersionUID = 1L;

    private final int status;
    private final Duration retryAfter;

    /** @param retryAfter how long the server asked us to stay away, zero when it did not say */
    public HttpStatusException(int status, Duration retryAfter, String message) {
        super(message);
        this.status = status;
        this.retryAfter = retryAfter;
    }

    public int status() {
        return status;
    }

    public Duration retryAfter() {
        return retryAfter;
    }
}
