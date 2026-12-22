package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class HttpDataFetcherTest {
    @Test
    void aBodyThatStallsFailsInsteadOfBlockingForGood() throws Exception {
        try (var server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            var connection = CompletableFuture.supplyAsync(() -> {
                try {
                    var socket = server.accept();
                    socket.getInputStream().read(new byte[4096]);
                    socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\npart"
                            .getBytes(StandardCharsets.US_ASCII));
                    return socket; // and then nothing more
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            });
            var client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
                    .version(HttpClient.Version.HTTP_1_1).build();
            var uri = URI.create("http://" + server.getInetAddress().getHostAddress() + ":" + server.getLocalPort());
            InputStream body = client.send(HttpRequest.newBuilder(uri).build(),
                    HttpResponse.BodyHandlers.ofInputStream()).body();
            HttpDataFetcher.closeAfter(body, Duration.ofMillis(200));
            assertTimeoutPreemptively(Duration.ofSeconds(10),
                    () -> assertThrows(IOException.class, () -> BundleCodec.readLimited(body, 1000)));
            connection.join().close();
        }
    }
}
