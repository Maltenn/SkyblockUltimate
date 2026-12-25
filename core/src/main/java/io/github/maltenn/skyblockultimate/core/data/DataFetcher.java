package io.github.maltenn.skyblockultimate.core.data;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;

/** Downloads one file. Called on a background worker, never on the client thread. */
@FunctionalInterface
public interface DataFetcher {
    /**
     * @param etag the ETag of the copy we have, for a cheap "not modified" answer
     * @param maxBytes refuse bodies larger than this
     */
    Response fetch(URI uri, Optional<String> etag, int maxBytes) throws IOException;

    /**
     * @param status HTTP status; 304 means unchanged and has an empty body
     * @param served the time by the server's clock, empty when it did not say; the PC's own clock may be hours off
     */
    record Response(int status, byte[] body, Optional<String> etag, Optional<Instant> served) {
        public Response(int status, byte[] body, Optional<String> etag) {
            this(status, body, etag, Optional.empty());
        }
    }
}
