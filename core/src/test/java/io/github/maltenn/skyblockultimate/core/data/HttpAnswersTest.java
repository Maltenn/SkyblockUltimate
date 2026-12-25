package io.github.maltenn.skyblockultimate.core.data;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpHeaders;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** {@link HttpDataFetcher} over real HTTP, against two servers on this PC of which one is allowed. */
class HttpAnswersTest {
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final ServerTime hourSlow = new ServerTime(() -> Instant.now().minusSeconds(3600), System::nanoTime);
    private HttpServer ours;
    private HttpServer foreign;
    private HttpDataFetcher fetcher;

    @BeforeEach
    void start() throws IOException {
        ours = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        foreign = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        ours.start();
        foreign.start();
        int port = ours.getAddress().getPort();
        fetcher = new HttpDataFetcher(uri -> uri.getPort() == port, "test", hourSlow);
    }

    @AfterEach
    void stop() {
        ours.stop(0);
        foreign.stop(0);
    }

    private static URI at(HttpServer server, String path) {
        return URI.create("http://localhost:" + server.getAddress().getPort() + path);
    }

    private void answer(HttpServer server, String path, int status, String body, String... headers) {
        server.createContext(path, exchange -> {
            requests.add(exchange.getRequestURI() + " " + exchange.getRequestHeaders().getFirst("If-None-Match"));
            for (int i = 0; i < headers.length; i += 2) exchange.getResponseHeaders().add(headers[i], headers[i + 1]);
            byte[] bytes = body.getBytes(UTF_8);
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    @Test
    void redirectsStayOnAllowedHostsAllTheWay() throws IOException {
        answer(ours, "/file", 302, "", "Location", "/asset?a=%2F1");
        answer(ours, "/asset", 200, "body", "ETag", "\"1\"");
        var response = fetcher.fetch(at(ours, "/file"), Optional.of("\"0\""), 100);
        assertArrayEquals("body".getBytes(UTF_8), response.body());
        assertEquals(Optional.of("\"1\""), response.etag());
        assertEquals(List.of("/file \"0\"", "/asset?a=%2F1 \"0\""), requests);

        requests.clear();
        answer(ours, "/away", 302, "", "Location", at(foreign, "/hop").toString());
        answer(foreign, "/hop", 302, "", "Location", at(ours, "/asset").toString());
        assertThrows(IOException.class, () -> fetcher.fetch(at(ours, "/away"), Optional.empty(), 100));
        assertEquals(List.of("/away null"), requests, "the other host was not even asked");

        answer(ours, "/loop", 302, "", "Location", "/loop");
        assertThrows(IOException.class, () -> fetcher.fetch(at(ours, "/loop"), Optional.empty(), 100));
        answer(ours, "/odd", 302, "", "Location", "http://[");
        assertThrows(IOException.class, () -> fetcher.fetch(at(ours, "/odd"), Optional.empty(), 100));
    }

    @Test
    void redirectsAndFilesBothTellTheTime() throws IOException {
        answer(ours, "/file", 302, "", "Location", "http://127.0.0.1:" + ours.getAddress().getPort() + "/asset");
        answer(ours, "/asset", 200, "body");
        fetcher.fetch(at(ours, "/file"), Optional.empty(), 100);
        assertTrue(hourSlow.offSeconds().isEmpty());
        fetcher.fetch(at(ours, "/file"), Optional.empty(), 100);
        long off = hourSlow.offSeconds().orElseThrow();
        assertTrue(off <= -3590 && off >= -3601, off + " s");
    }

    @Test
    void onlyHttpsToAListedHost() {
        var real = new HttpDataFetcher(Set.of("localhost"), "test", hourSlow);
        var thrown = assertThrows(IOException.class, () -> real.fetch(at(ours, "/file"), Optional.empty(), 100));
        assertTrue(thrown.getMessage().startsWith("host not allowed"), thrown.getMessage());
    }

    @Test
    void saysWhatTheServerAnswered() throws IOException {
        answer(ours, "/busy", 429, "{}", "Retry-After", "120");
        var busy = assertThrows(HttpStatusException.class, () -> fetcher.fetch(at(ours, "/busy"), Optional.empty(), 100));
        assertEquals(429, busy.status());
        assertEquals(Duration.ofMinutes(2), busy.retryAfter());
        answer(ours, "/same", 304, "");
        assertEquals(304, fetcher.fetch(at(ours, "/same"), Optional.of("\"0\""), 100).status());
        answer(ours, "/big", 200, "x".repeat(101));
        assertThrows(IOException.class, () -> fetcher.fetch(at(ours, "/big"), Optional.empty(), 100));
    }

    @Test
    void retryAfterInEveryShape() {
        Instant now = Instant.parse("2026-12-24T12:00:00Z");
        String noon = "Thu, 24 Dec 2026 12:00:00 GMT";
        String later = "Thu, 24 Dec 2026 12:05:00 GMT";
        assertEquals(0, wait(now, Map.of()));
        for (String nothing : List.of("", "-5", "soon", "1.5", noon, "Wed, 23 Dec 2026 12:00:00 GMT")) {
            assertEquals(0, wait(now, Map.of("Retry-After", nothing)), nothing);
        }
        assertEquals(60, wait(now, Map.of("Retry-After", "60")));
        for (String large : List.of("3601", "9999999", "99999999999999999999999", "Thu, 24 Dec 2099 12:00:00 GMT")) {
            assertEquals(3600, wait(now, Map.of("Retry-After", large)), large);
        }
        assertEquals(300, wait(now, Map.of("Retry-After", later)));
        assertEquals(300, wait(now.minusSeconds(86400), Map.of("Retry-After", later, "Date", noon)), "by the server's clock");
    }

    private static long wait(Instant now, Map<String, String> headers) {
        var all = headers.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> List.of(e.getValue()),
                (a, b) -> a, TreeMap::new));
        return RetryAfter.read(HttpHeaders.of(all, (name, value) -> true), now, Duration.ofHours(1)).toSeconds();
    }

    @Test
    void theServersOwnTimeComesWithTheAnswer() throws IOException {
        answer(ours, "/dated", 200, "{}");
        Instant served = fetcher.fetch(at(ours, "/dated"), Optional.empty(), 100).served().orElseThrow();
        assertTrue(Duration.between(served, Instant.now()).abs().compareTo(Duration.ofMinutes(1)) < 0, served::toString);
    }
}
