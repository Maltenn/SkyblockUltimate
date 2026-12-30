package io.github.maltenn.skyblockultimate.platform.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** The live connection of the party finder, in front of {@link FakeBackend}, which gets every other request. */
final class FakeSocketServer implements AutoCloseable {
    private final ServerSocket server;
    private final int behind;
    final List<Client> clients = new CopyOnWriteArrayList<>();
    final List<String> asked = new CopyOnWriteArrayList<>();
    /** What a request for a socket gets, 101 for a socket. */
    volatile int status = 101;
    volatile String greeting = "";
    /** A connection that still looks open and says nothing any more. */
    volatile boolean mute;

    /** One open socket, as the server sees it. */
    static final class Client {
        private final OutputStream out;
        final List<String> heard = new CopyOnWriteArrayList<>();
        volatile boolean gone;

        Client(OutputStream out) {
            this.out = out;
        }

        void send(String text) throws IOException {
            frame(1, text.getBytes(StandardCharsets.UTF_8));
        }

        void close(int code) throws IOException {
            frame(8, new byte[] {(byte) (code >> 8), (byte) code});
        }

        private synchronized void frame(int kind, byte[] body) throws IOException {
            out.write(0x80 | kind);
            if (body.length < 126) {
                out.write(body.length);
            } else {
                out.write(126);
                out.write(body.length >> 8);
                out.write(body.length);
            }
            out.write(body);
            out.flush();
        }
    }

    FakeSocketServer(URI behind) throws IOException {
        this.behind = behind.getPort();
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        start(() -> {
            while (!server.isClosed()) {
                Socket socket = server.accept();
                start(() -> handle(socket));
            }
        });
    }

    URI address() {
        return URI.create("http://localhost:" + server.getLocalPort() + "/");
    }

    private interface Work {
        void run() throws Exception;
    }

    private static void start(Work work) {
        Thread.ofVirtual().start(() -> {
            try {
                work.run();
            } catch (Exception over) {
                // a closed connection ends its thread
            }
        });
    }

    private void handle(Socket socket) throws Exception {
        try (socket) {
            InputStream in = socket.getInputStream();
            var read = new ByteArrayOutputStream();
            while (!read.toString(StandardCharsets.ISO_8859_1).endsWith("\r\n\r\n")) {
                int next = in.read();
                if (next < 0) {
                    return;
                }
                read.write(next);
            }
            String head = read.toString(StandardCharsets.ISO_8859_1);
            if (!head.toLowerCase(java.util.Locale.ROOT).contains("upgrade: websocket")) {
                try (var onward = new Socket(InetAddress.getLoopbackAddress(), behind)) {
                    onward.getOutputStream().write(read.toByteArray());
                    start(() -> in.transferTo(onward.getOutputStream()));
                    onward.getInputStream().transferTo(socket.getOutputStream());
                }
                return;
            }
            asked.add(head);
            OutputStream out = socket.getOutputStream();
            if (status != 101) {
                out.write(("HTTP/1.1 " + status + " No\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                return;
            }
            String key = head.replaceAll("(?is).*sec-websocket-key: *([^\r]+)\r.*", "$1");
            String accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1")
                    .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.ISO_8859_1)));
            out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                    + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
            var client = new Client(out);
            if (!greeting.isEmpty()) {
                client.send(greeting);
            }
            clients.add(client);
            try {
                listen(in, client);
            } finally {
                client.gone = true;
            }
        }
    }

    /** What the mod sends is short and masked. */
    private void listen(InputStream in, Client client) throws IOException {
        while (true) {
            int kind = in.read();
            if (kind < 0 || (kind & 15) == 8) {
                return;
            }
            int length = in.read() & 127;
            byte[] mask = in.readNBytes(4);
            byte[] body = in.readNBytes(length);
            for (int i = 0; i < body.length; i++) {
                body[i] ^= mask[i % 4];
            }
            if (!mute) {
                client.send("{\"type\":\"pong\"}");
            }
            client.heard.add(new String(body, StandardCharsets.UTF_8));
        }
    }

    @Override
    public void close() throws IOException {
        server.close();
    }
}
