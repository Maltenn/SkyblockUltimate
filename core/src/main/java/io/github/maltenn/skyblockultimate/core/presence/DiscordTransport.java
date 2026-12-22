package io.github.maltenn.skyblockultimate.core.presence;

import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import java.io.Closeable;
import java.io.IOException;

/** Sequential byte transport, owned exclusively by the presence worker. */
@Internal
public interface DiscordTransport extends Closeable {
    void open() throws IOException;
    void write(byte[] frame) throws IOException;
    int read(byte[] bytes, int offset, int length) throws IOException;
    /** Passive endpoint check, never sends activity or overlaps a pipe read. */
    default boolean gone() { return false; }
    @Override void close() throws IOException;
}
