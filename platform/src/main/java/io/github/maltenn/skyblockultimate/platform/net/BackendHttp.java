package io.github.maltenn.skyblockultimate.platform.net;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.data.RetryAfter;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * One JSON request at a time to the backend. Blocks, so only on the backend's own thread. The time limit is
 * for the whole exchange, body included. Redirects are not followed: a session must not travel to another host.
 */
final class BackendHttp {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final Duration LONGEST_ASKED = Duration.ofHours(1);
    /** The close code of a connection that ended without one. */
    static final int BROKEN = 1006;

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

    /** An open WebSocket. Any thread; what it hears comes on a thread of the network. */
    interface Socket {
        void send(String text);

        /** Without a goodbye, so that it never waits. */
        void drop();
    }

    /** What opening a socket gave: the socket, or the status the server refused it with. */
    record Opened(Socket socket, Answer refused) {
    }

    /**
     * @param heard each whole message
     * @param closed once at the end, with the close code, or 1006 when the connection just broke
     */
    Opened open(String path, String token, Consumer<String> heard, IntConsumer closed) throws BackendException {
        var ears = new Ears(heard, closed);
        URI uri = origin.resolve(path);
        try {
            uri = new URI(uri.toString().replaceFirst("^http", "ws"));
            var socket = client.newWebSocketBuilder().connectTimeout(timeout).header("User-Agent", userAgent)
                    .header("Authorization", "Bearer " + token).buildAsync(uri, ears)
                    .get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            return new Opened(new Socket() {
                @Override
                public void send(String text) {
                    socket.sendText(text, true).exceptionally(broken -> {
                        ears.end(BROKEN);
                        return null;
                    });
                }

                @Override
                public void drop() {
                    ears.end(BROKEN);
                    socket.abort();
                }
            }, null);
        } catch (InterruptedException e) {
            ears.end(BROKEN);
            Thread.currentThread().interrupt();
            throw new BackendException(Kind.STOPPED);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof WebSocketHandshakeException refused && refused.getResponse() != null) {
                var response = refused.getResponse();
                return new Opened(null, new Answer(response.statusCode(), new JsonObject(),
                        RetryAfter.read(response.headers(), Instant.now(), LONGEST_ASKED).toSeconds()));
            }
            throw new BackendException(Kind.AWAY);
        } catch (TimeoutException | URISyntaxException | IllegalArgumentException e) {
            ears.end(BROKEN);
            throw new BackendException(Kind.AWAY);
        }
    }

    /** Puts messages together. After the end, whoever said it, nothing more is told. */
    private static final class Ears implements WebSocket.Listener {
        private final Consumer<String> heard;
        private final IntConsumer closed;
        private final StringBuilder message = new StringBuilder();
        private final AtomicBoolean over = new AtomicBoolean();

        Ears(Consumer<String> heard, IntConsumer closed) {
            this.heard = heard;
            this.closed = closed;
        }

        void end(int code) {
            if (over.compareAndSet(false, true)) {
                closed.accept(code);
            }
        }

        @Override
        public void onOpen(WebSocket socket) {
            if (over.get()) {
                socket.abort(); // it took too long and nobody waits any more
            } else {
                socket.request(1);
            }
        }

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            message.append(data);
            if (message.length() > MAX_BYTES) {
                end(BROKEN);
                socket.abort();
                return null;
            }
            if (last && !over.get()) {
                heard.accept(message.toString());
            }
            if (last) {
                message.setLength(0);
            }
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
            end(code);
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            end(BROKEN);
        }
    }

    /** Null when it is no JSON object. */
    static JsonObject json(String text) {
        return json(text.getBytes(StandardCharsets.UTF_8));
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
