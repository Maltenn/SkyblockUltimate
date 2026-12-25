package io.github.maltenn.skyblockultimate.platform.net;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.data.RetryAfter;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * One JSON request at a time to the backend. Blocks, so only on the backend's own thread. The time limit is
 * for the whole exchange, body included. Redirects are not followed: a session must not travel to another host.
 */
final class BackendHttp {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final Duration LONGEST_ASKED = Duration.ofHours(1);

    /**
     * @param body empty when the answer had none or it was no JSON object; the latter only with an error status
     * @param retryAfter seconds the server asked us to stay away, 0 when it did not say
     */
    record Answer(int status, JsonObject body, long retryAfter) {
    }

    private final URI origin;
    private final String userAgent;
    private final Duration timeout;
    private final HttpClient client;

    BackendHttp(URI origin, String userAgent, Duration timeout) {
        this.origin = origin;
        this.userAgent = userAgent;
        this.timeout = timeout;
        this.client = HttpClient.newBuilder().connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    /** @param token our own session token, or null; never the player's Minecraft token */
    Answer send(String method, String path, String token, JsonObject body) throws BackendException {
        var request = HttpRequest.newBuilder(origin.resolve(path)).timeout(timeout)
                .header("User-Agent", userAgent).header("Accept", "application/json")
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body.toString()));
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        var pending = client.sendAsync(request.build(), BodyHandlers.limiting(BodyHandlers.ofByteArray(), MAX_BYTES));
        try {
            var response = pending.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            int status = response.statusCode();
            JsonObject answer = json(response.body());
            if (answer == null && status >= 200 && status < 300 && status != 204) {
                // Somebody else's page or half an answer. Taken for a yes, it could report an account as deleted.
                throw new BackendException(Kind.AWAY);
            }
            return new Answer(status, answer == null ? new JsonObject() : answer,
                    RetryAfter.read(response.headers(), Instant.now(), LONGEST_ASKED).toSeconds());
        } catch (InterruptedException e) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new BackendException(Kind.STOPPED);
        } catch (ExecutionException | TimeoutException e) {
            pending.cancel(true);
            throw new BackendException(Kind.AWAY);
        }
    }

    /** Null when it is no JSON object. */
    private static JsonObject json(byte[] body) {
        try {
            var root = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
            return root.isJsonObject() ? root.getAsJsonObject() : null;
        } catch (JsonParseException e) {
            return null;
        }
    }
}
