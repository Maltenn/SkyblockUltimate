package io.github.maltenn.skyblockultimate.core.data;

import java.io.IOException;
import java.net.URI;
import java.util.Optional;

/** Downloads one file. Called on a background worker, never on the client thread. */
@FunctionalInterface
public interface DataFetcher {
    /**
     * @param etag the ETag of the copy we have, for a cheap "not modified" answer
     * @param maxBytes refuse bodies larger than this
     */
    Response fetch(URI uri, Optional<String> etag, int maxBytes) throws IOException;

    /** @param status HTTP status; 304 means unchanged and has an empty body */
    record Response(int status, byte[] body, Optional<String> etag) {
    }
}
