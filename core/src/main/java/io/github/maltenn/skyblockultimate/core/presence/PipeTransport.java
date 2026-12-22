package io.github.maltenn.skyblockultimate.core.presence;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ByteChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

final class PipeTransport implements DiscordTransport {
    private ByteChannel channel;
    private Closeable connection;
    private Path endpoint;
    private Object identity;

    static List<String> candidates(String osName, Map<String, String> env) {
        List<String> paths = new ArrayList<>();
        if (osName.startsWith("Windows")) {
            add(paths, "\\\\.\\pipe\\");
        } else {
            var bases = new LinkedHashSet<String>();
            for (String key : List.of("XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP")) {
                String base = env.get(key);
                if (base != null && !base.isBlank()) bases.add(base.endsWith("/") ? base : base + "/");
            }
            bases.add("/tmp/");
            for (String base : bases) {
                for (String sub : List.of("", "app/com.discordapp.Discord/", "app/com.discordapp.DiscordCanary/",
                        "snap.discord/", ".flatpak/com.discordapp.Discord/xdg-run/")) add(paths, base + sub);
            }
        }
        return paths;
    }

    private static void add(List<String> paths, String prefix) {
        for (int i = 0; i < 10; i++) paths.add(prefix + "discord-ipc-" + i);
    }

    @Override public void open() throws IOException {
        String os = System.getProperty("os.name");
        for (String path : candidates(os, System.getenv())) {
            try {
                if (os.startsWith("Windows")) {
                    var file = new RandomAccessFile(path, "rw");
                    connection = file;
                } else {
                    var socket = SocketChannel.open(StandardProtocolFamily.UNIX);
                    connection = socket;
                    socket.connect(UnixDomainSocketAddress.of(path));
                    channel = socket;
                }
                endpoint = Path.of(path);
                identity = identity();
                return;
            } catch (IOException | IllegalArgumentException unavailable) {
                close();
            }
        }
        throw new IOException("Discord unavailable");
    }

    // With unchanged text there may be no request/reply for hours. Detect a disappearing
    // named pipe or replaced Unix socket without sending a heartbeat or scanning processes.
    private Object identity() {
        try {
            if (connection instanceof RandomAccessFile) {
                try (var paths = Files.newDirectoryStream(endpoint.getParent(), endpoint.getFileName().toString())) {
                    return paths.iterator().hasNext() ? Boolean.TRUE : Boolean.FALSE;
                }
            }
            return Files.readAttributes(endpoint, BasicFileAttributes.class).fileKey();
        } catch (java.nio.file.NoSuchFileException absent) {
            return Boolean.FALSE;
        } catch (IOException | DirectoryIteratorException | UnsupportedOperationException unavailable) {
            return null;
        }
    }

    @Override public boolean gone() {
        if (identity == null || Boolean.FALSE.equals(identity)) return false;
        Object current = identity();
        return current != null && !identity.equals(current);
    }

    @Override public void write(byte[] frame) throws IOException {
        if (connection instanceof RandomAccessFile file) {
            file.write(frame);
            return;
        }
        ByteBuffer buffer = ByteBuffer.wrap(frame);
        while (buffer.hasRemaining()) channel.write(buffer);
    }

    @Override public int read(byte[] bytes, int offset, int length) throws IOException {
        if (connection instanceof RandomAccessFile file) return file.read(bytes, offset, length);
        return channel.read(ByteBuffer.wrap(bytes, offset, length));
    }

    @Override public void close() throws IOException {
        var old = connection;
        connection = null;
        channel = null;
        if (old != null) old.close();
    }
}
