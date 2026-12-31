package io.github.maltenn.skyblockultimate.platform.net;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The backend and Mojang in one, on this PC, with the answers of {@code tools/backend/src}. Signing in works
 * only when the nonce it gave out was joined at "Mojang" first.
 */
final class FakeBackend implements AutoCloseable {
    static final UUID PLAYER = UUID.fromString("11111111-2222-4333-8444-555555555555");
    static final String ACCESS_TOKEN = "minecraft-access-token-that-only-mojang-may-see";

    /** @param text the whole request as received: line, headers and body */
    record Request(String line, String text, String body) {
    }

    private record Answer(int status, String body, String retryAfter) {
    }

    final List<Request> requests = new CopyOnWriteArrayList<>();
    final AtomicInteger joins = new AtomicInteger();
    private final Map<String, Boolean> joined = new ConcurrentHashMap<>();
    private final Map<String, Answer> answers = new ConcurrentHashMap<>();
    private final AtomicInteger signIns = new AtomicInteger();
    private final HttpServer server;
    private final InstantSource clock;
    /** The one session that counts; empty after a delete or a sign-out. */
    volatile String session = "";
    volatile long sessionMillis = 12 * 3600_000L;
    volatile long stallMillis;
    /** One request per connection, for {@link FakeSocketServer}, which looks at the first one only. */
    volatile boolean hangsUp;

    FakeBackend(InstantSource clock) throws IOException {
        this.clock = clock;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "fake backend");
            thread.setDaemon(true);
            return thread;
        }));
        server.createContext("/", this::handle);
        server.start();
    }

    URI address() {
        return URI.create("http://localhost:" + server.getAddress().getPort() + "/");
    }

    /** {@code request} such as {@code "GET /v1/me"}. */
    void answer(String request, int status, String body) {
        answers.put(request, new Answer(status, body, null));
    }

    void answer(String request, int status, String body, int retryAfter) {
        answer(request, status, body, String.valueOf(retryAfter));
    }

    void answer(String request, int status, String body, String retryAfter) {
        answers.put(request, new Answer(status, body, retryAfter));
    }

    /** Back to the usual answer. */
    void forget(String request) {
        answers.remove(request);
    }

    /** Stands in for the game's session service. */
    void join(UUID profile, String accessToken, String serverId) throws AuthenticationException {
        joins.incrementAndGet();
        if (!accessToken.equals(ACCESS_TOKEN)) {
            throw new AuthenticationException("bad token " + accessToken);
        }
        joined.put(serverId, true);
    }

    List<String> lines() {
        return requests.stream().map(Request::line).toList();
    }

    long count(String line) {
        return lines().stream().filter(line::equals).count();
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String line = exchange.getRequestMethod() + " " + exchange.getRequestURI();
        requests.add(new Request(line, line + "\n" + exchange.getRequestHeaders().entrySet() + "\n" + body, body));
        if (stallMillis > 0) {
            try {
                Thread.sleep(stallMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        Answer answer = respond(line, body, exchange.getRequestHeaders().getFirst("Authorization"));
        if (answer.retryAfter != null) {
            exchange.getResponseHeaders().add("Retry-After", answer.retryAfter);
        }
        if (hangsUp) {
            exchange.getResponseHeaders().add("Connection", "close");
        }
        byte[] bytes = answer.body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(answer.status, bytes.length == 0 ? -1 : bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private Answer respond(String line, String body, String authorization) {
        Answer set = answers.get(line);
        if (line.equals("POST /v1/auth/start")) {
            String nonce = String.format("%040x", 0xabc000 + requests.size());
            return set != null ? set : new Answer(200, "{\"nonce\":\"" + nonce + "\",\"expires\":1}", null);
        }
        if (line.equals("POST /v1/auth/finish")) {
            if (!joined(body)) {
                return new Answer(401, "{\"error\":\"not_joined\"}", null);
            }
            session = "session." + signIns.incrementAndGet();
            return set != null ? set : new Answer(200, "{\"token\":\"" + session + "\",\"uuid\":\""
                    + BackendJson.plain(PLAYER) + "\",\"name\":\"Tester\",\"expires\":"
                    + clock.instant().plusMillis(sessionMillis).toEpochMilli() + "}", null);
        }
        if (line.equals("POST /v1/privacy/export") || line.equals("POST /v1/privacy/delete")) {
            if (!joined(body)) {
                return new Answer(401, "{\"error\":\"not_joined\"}", null);
            }
            if (line.endsWith("delete") && set == null) {
                session = "";
                return new Answer(204, "", null);
            }
            return set != null ? set : new Answer(200, "{}", null);
        }
        if (session.isEmpty() || !("Bearer " + session).equals(authorization)) {
            return new Answer(401, "{\"error\":\"unauthorized\"}", null);
        }
        return set != null ? set : new Answer(404, "{\"error\":\"not_found\"}", null);
    }

    /** Whether the nonce in {@code body} was joined at "Mojang"; that counts once. */
    private boolean joined(String body) {
        JsonObject sent = JsonParser.parseString(body).getAsJsonObject();
        return joined.remove(SessionServiceJoin.serverId(sent.get("nonce").getAsString())) != null;
    }

    @Override
    public void close() {
        server.stop(0);
    }

    /** A clock the test moves. */
    static final class Clock implements InstantSource {
        volatile Instant now = Instant.parse("2026-12-23T12:00:00Z");

        @Override
        public Instant instant() {
            return now;
        }

        void pass(java.time.Duration time) {
            now = now.plus(time);
        }
    }
}
