package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class MicRecorderTest {
    @Test
    void headerIsAMono16BitPcmWave() {
        ByteBuffer b = ByteBuffer.wrap(MicRecorder.header(16000, 32000)).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(44, b.capacity());
        assertEquals("RIFF", new String(b.array(), 0, 4, StandardCharsets.US_ASCII));
        assertEquals(36 + 32000, b.getInt(4));
        assertEquals("WAVE", new String(b.array(), 8, 4, StandardCharsets.US_ASCII));
        assertEquals(1, b.getShort(20)); // PCM
        assertEquals(1, b.getShort(22)); // mono
        assertEquals(16000, b.getInt(24));
        assertEquals(32000, b.getInt(28)); // bytes per second
        assertEquals(16, b.getShort(34));
        assertEquals("data", new String(b.array(), 36, 4, StandardCharsets.US_ASCII));
        assertEquals(32000, b.getInt(40));
    }

    @Test
    void peakReadsSignedLittleEndianSamples() {
        byte[] pcm = {0x10, 0x00, (byte) 0x00, (byte) 0x80, 0x01};
        assertEquals(32768, MicRecorder.peak(pcm, pcm.length));
        assertEquals(16, MicRecorder.peak(pcm, 2));
    }
}
