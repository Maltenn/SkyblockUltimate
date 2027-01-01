package io.github.maltenn.skyblockultimate.platform.net;

import java.net.URI;
import java.util.Optional;
import java.util.Set;

/**
 * Where the backend is. In the code on purpose: remote data may never add a network host
 * (docs/architecture.md section 7.3).
 */
final class BackendAddress {
    /** The origin that {@code npm run deploy} printed (Marc, 2026-12-31). */
    private static final String ADDRESS = "https://skyblockultimate-backend.ourspace-api.workers.dev";
    /** For a test server: {@code -Dsbu.backend.address=http://localhost:8787}. */
    private static final String PROPERTY = "sbu.backend.address";
    /** Fabric sets it in a client game test, which must never reach the real server. */
    private static final String GAME_TEST = "fabric.client.gametest";
    private static final Set<String> THIS_PC = Set.of("localhost", "127.0.0.1", "[::1]");

    private BackendAddress() {
    }

    static Optional<URI> current() {
        return parse(System.getProperty(PROPERTY, System.getProperty(GAME_TEST) == null ? ADDRESS : ""));
    }

    /** An origin only. Anything but HTTPS is refused, except to this PC. */
    static Optional<URI> parse(String text) {
        try {
            URI uri = URI.create(text.strip());
            boolean safe = "https".equals(uri.getScheme())
                    || "http".equals(uri.getScheme()) && THIS_PC.contains(String.valueOf(uri.getHost()));
            boolean origin = uri.getHost() != null && uri.getUserInfo() == null && uri.getQuery() == null
                    && uri.getFragment() == null && (uri.getPath().isEmpty() || uri.getPath().equals("/"));
            return safe && origin ? Optional.of(uri.resolve("/")) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
