package io.github.maltenn.skyblockultimate.core.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;

/**
 * Unpacks a pasted code. JDK 25 recursively calls read for concatenated gzip members: a string of
 * empty members can exhaust the stack without ever reaching a byte limit, so a second one is refused.
 */
public final class SingleMemberGzip extends GZIPInputStream {
    private boolean reading;

    public SingleMemberGzip(byte[] bytes) throws IOException {
        super(new ByteArrayInputStream(bytes));
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        if (reading) throw new IOException("multiple gzip members");
        reading = true;
        try {
            return super.read(buffer, offset, length);
        } finally {
            reading = false;
        }
    }
}
