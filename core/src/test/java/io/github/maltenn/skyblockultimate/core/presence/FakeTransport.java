package io.github.maltenn.skyblockultimate.core.presence;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

final class FakeTransport implements DiscordTransport {
    final List<byte[]> writes = new ArrayList<>();
    final ArrayDeque<byte[]> replies = new ArrayDeque<>();
    int opens;
    boolean gone, closed;
    @Override public boolean gone() { return gone; }
    private ByteArrayInputStream input = new ByteArrayInputStream(new byte[0]);

    void reply(int op, String json) { replies.add(DiscordFrames.encode(op, json)); }
    @Override public void open() { opens++; closed = false; }
    @Override public void write(byte[] frame) { writes.add(frame); }
    @Override public int read(byte[] bytes, int offset, int length) throws IOException {
        if (input.available() == 0) {
            if (replies.isEmpty()) return -1;
            input = new ByteArrayInputStream(replies.remove());
        }
        return input.read(bytes, offset, 1);
    }
    @Override public void close() { closed = true; }
}
