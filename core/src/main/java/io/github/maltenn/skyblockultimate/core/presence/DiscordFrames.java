package io.github.maltenn.skyblockultimate.core.presence;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

record DiscordFrames(int op, String json) {
    static final int HANDSHAKE = 0, FRAME = 1, CLOSE = 2, PING = 3, PONG = 4;

    static byte[] encode(int op, String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(op).putInt(body.length).put(body).array();
    }

    static DiscordFrames decode(DiscordTransport pipe) throws IOException {
        var header = ByteBuffer.wrap(exact(pipe, 8)).order(ByteOrder.LITTLE_ENDIAN);
        int op = header.getInt();
        int size = header.getInt();
        if (size < 0 || size > 65536) throw new IOException("Invalid Discord frame length");
        return new DiscordFrames(op, new String(exact(pipe, size), StandardCharsets.UTF_8));
    }

    private static byte[] exact(DiscordTransport pipe, int size) throws IOException {
        byte[] bytes = new byte[size];
        for (int offset = 0; offset < size;) {
            int count = pipe.read(bytes, offset, size - offset);
            if (count <= 0) throw new EOFException();
            offset += count;
        }
        return bytes;
    }
}
