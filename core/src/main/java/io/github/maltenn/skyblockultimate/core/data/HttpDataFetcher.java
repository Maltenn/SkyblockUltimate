package io.github.maltenn.skyblockultimate.core.data;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * {@link DataFetcher} over HTTPS with the JDK client: short timeouts, a size limit, and an
 * allowlist checked on the final host after redirects (GitHub release downloads redirect to its
 * asset host). Until the mod's shared HTTP service exists (architecture section 6), this is the
 * only network code of the data client.
 */
public final class HttpDataFetcher implements DataFetcher {
    /** GitHub, and the hosts its release downloads redirect to. */
    public static final Set<String> GITHUB_HOSTS =
            Set.of("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com");

    private static final Duration BODY_TIMEOUT = Duration.ofSeconds(90);

    private final HttpClient client;
    private final Set<String> allowedHosts;
    private final String userAgent;

    public HttpDataFetcher(Set<String> allowedHosts, String userAgent) {
        this.allowedHosts = Set.copyOf(allowedHosts);
        this.userAgent = userAgent;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public Response fetch(URI uri, Optional<String> etag, int maxBytes) throws IOException {
        checkHost(uri);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", userAgent)
                .GET();
        etag.ifPresent(tag -> request.header("If-None-Match", tag));
        try {
            HttpResponse<InputStream> response = client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
            checkHost(response.uri());
            var limit = closeAfter(response.body(), BODY_TIMEOUT);
            try (InputStream body = response.body()) {
                if (response.statusCode() == 304) {
                    return new Response(304, new byte[0], etag);
                }
                if (response.statusCode() != 200) {
                    throw new IOException("HTTP " + response.statusCode() + " for " + uri);
                }
                if (response.headers().firstValueAsLong("Content-Length").orElse(0) > maxBytes) {
                    throw new IOException("response larger than " + maxBytes + " bytes");
                }
                return new Response(200, BundleCodec.readLimited(body, maxBytes), response.headers().firstValue("ETag"));
            } finally {
                limit.cancel(false);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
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
        if (!"https".equals(uri.getScheme()) || !allowedHosts.contains(uri.getHost())) {
            throw new IOException("host not allowed: " + uri.getScheme() + "://" + uri.getHost());
        }
    }
}
