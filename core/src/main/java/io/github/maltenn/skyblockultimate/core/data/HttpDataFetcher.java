package io.github.maltenn.skyblockultimate.core.data;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * {@link DataFetcher} over HTTPS with the JDK client: short timeouts, a size limit, and an
 * allowlist checked before every request, those of a redirect included (GitHub release downloads
 * redirect to its asset host): a host that is not on it never hears from the player's PC. Until the mod's shared HTTP service exists (architecture section 6), this is the
 * only network code of the data client.
 */
public final class HttpDataFetcher implements DataFetcher {
    /** GitHub, and the hosts its release downloads redirect to. */
    public static final Set<String> GITHUB_HOSTS =
            Set.of("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com");

    private static final Duration BODY_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration LONGEST_ASKED = Duration.ofHours(1);
    private static final Set<Integer> REDIRECTS = Set.of(301, 302, 303, 307, 308);
    private static final int MOST_REDIRECTS = 5;

    private final Predicate<URI> allowed;
    private final String userAgent;
    private final ServerTime serverTime;

    /** @param serverTime told the time of every answer, also of a redirect: GitHub makes that fresh, the file is cached */
    public HttpDataFetcher(Set<String> allowedHosts, String userAgent, ServerTime serverTime) {
        this(onHttps(Set.copyOf(allowedHosts)), userAgent, serverTime);
    }

    /** For tests: a server on this PC has neither HTTPS nor a name of its own. */
    HttpDataFetcher(Predicate<URI> allowed, String userAgent, ServerTime serverTime) {
        this.serverTime = serverTime;
        this.allowed = allowed;
        this.userAgent = userAgent;
    }

    /**
     * One for all fetchers, with its one thread and its open connections, and made by the first download on that
     * download's thread: reading the certificates of this PC takes a while.
     */
    private static final class Shared {
        static final HttpClient CLIENT = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    private static Predicate<URI> onHttps(Set<String> hosts) {
        return uri -> "https".equals(uri.getScheme()) && uri.getHost() != null && hosts.contains(uri.getHost());
    }

    @Override
    public Response fetch(URI uri, Optional<String> etag, int maxBytes) throws IOException {
        URI at = uri;
        for (int hops = 0; hops <= MOST_REDIRECTS; hops++) {
            checkHost(at);
            HttpRequest.Builder request = HttpRequest.newBuilder(at)
                    .timeout(Duration.ofSeconds(30))
                    .header("User-Agent", userAgent)
                    .GET();
            etag.ifPresent(tag -> request.header("If-None-Match", tag));
            HttpResponse<InputStream> response;
            var sent = serverTime.now();
            try {
                response = Shared.CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted", e);
            }
            serverTime.answer(at.getHost(), response.headers().firstValue("Date"), response.headers().firstValue("Age"), sent);
            var limit = closeAfter(response.body(), BODY_TIMEOUT);
            try (InputStream body = response.body()) {
                int status = response.statusCode();
                String next = response.headers().firstValue("Location").orElse("");
                if (REDIRECTS.contains(status) && !next.isEmpty()) {
                    at = resolve(at, next);
                    continue;
                }
                if (status == 304) {
                    return new Response(304, new byte[0], etag, RetryAfter.served(response.headers()));
                }
                if (status != 200) {
                    throw new HttpStatusException(status,
                            RetryAfter.read(response.headers(), Instant.now(), LONGEST_ASKED), "HTTP " + status + " for " + uri);
                }
                if (response.headers().firstValue("Content-Length").filter(size -> !size.matches("[0-9]{1,9}")
                        || Long.parseLong(size) > maxBytes).isPresent()) {
                    throw new IOException("response larger than " + maxBytes + " bytes");
                }
                return new Response(200, BundleCodec.readLimited(body, maxBytes), response.headers().firstValue("ETag"),
                        RetryAfter.served(response.headers()));
            } finally {
                limit.cancel(false);
            }
        }
        throw new IOException("too many redirects for " + uri);
    }

    private static URI resolve(URI from, String location) throws IOException {
        try {
            return from.resolve(location);
        } catch (IllegalArgumentException e) {
            throw new IOException("unreadable redirect from " + from.getHost());
        }
    }

    /**
     * The request timeout ends with the headers, so a connection that dies in the middle of the
     * body would block the download thread for good. Closing the stream makes its read fail.
     */
    static CompletableFuture<Void> closeAfter(InputStream body, Duration limit) {
        return CompletableFuture.runAsync(() -> {
            try {
                body.close();
            } catch (IOException e) {
                // the reader notices either way
            }
        }, CompletableFuture.delayedExecutor(limit.toMillis(), TimeUnit.MILLISECONDS));
    }

    private void checkHost(URI uri) throws IOException {
        if (!allowed.test(uri)) {
            throw new IOException("host not allowed: " + uri.getScheme() + "://" + uri.getHost());
        }
    }
}
