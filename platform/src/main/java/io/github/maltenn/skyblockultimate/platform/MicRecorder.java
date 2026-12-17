package io.github.maltenn.skyblockultimate.platform;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The playtest's opt-in microphone ({@code /sbu playtest mic on}, docs/guides/playtest.md): records
 * the system's default input to a mono 16-bit WAV file next to the recording, so the report tool can
 * transcribe it locally and put each remark under the step it was said in. Nothing is sent anywhere.
 *
 * <p>Uses the Java Sound API ({@code javax.sound.sampled}); a Java runtime without it, or a
 * microphone the system refuses, makes {@link #start} throw and the playtest goes on without sound.
 * The WAV header is rewritten every few seconds, so a crash still leaves a playable file.
 */
final class MicRecorder {
    private static final Logger LOG = LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID);
    /** Whisper works at 16 kHz; the others are fallbacks for devices that refuse it. */
    private static final float[] RATES = {16000f, 44100f, 48000f};
    private static final int HEADER = 44;
    private static final long PATCH_EVERY_MS = 3000;
    /** Peak below this (of 32767) counts as silence. */
    private static final int SILENT_PEAK = 300;

    private volatile Thread thread;
    private volatile boolean running;
    private volatile long lastSound;
    private Path file;
    private int rate;
    private long startWall;

    boolean isOn() {
        return running;
    }

    Path file() {
        return file;
    }

    int sampleRate() {
        return rate;
    }

    /** Milliseconds since the epoch at which the first sample was taken. */
    long startWall() {
        return startWall;
    }

    /** True when the microphone has been on for 15 seconds and heard nothing above a whisper. */
    boolean silent() {
        return running && System.currentTimeMillis() - lastSound > 15_000;
    }

    /**
     * Opens the default microphone and starts writing {@code wav}. Throws with a readable reason when
     * there is no microphone, the system refuses it, or this Java has no sound support.
     */
    void start(Path wav) throws IOException {
        if (running) {
            return;
        }
        Object line;
        try {
            line = Sound.open(RATES);
        } catch (LinkageError e) {
            throw new IOException("this Java runtime has no sound support (javax.sound)", e);
        }
        Files.createDirectories(wav.getParent());
        RandomAccessFile out = new RandomAccessFile(wav.toFile(), "rw");
        out.setLength(0);
        rate = Sound.rate(line);
        out.write(header(rate, 0));
        file = wav;
        running = true;
        startWall = System.currentTimeMillis();
        lastSound = startWall;
        Sound.start(line);
        Thread t = new Thread(() -> capture(line, out), "SkyblockUltimate microphone");
        t.setDaemon(true);
        thread = t;
        t.start();
    }

    /** Stops and finishes the file. Waits up to a second for the last samples. */
    void stop() {
        if (!running) {
            return;
        }
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try {
                t.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void capture(Object line, RandomAccessFile out) {
        byte[] buffer = new byte[rate / 10 * 2]; // 100 ms
        long data = 0;
        long patched = System.currentTimeMillis();
        try (out) {
            while (running) {
                int n = Sound.read(line, buffer);
                if (n <= 0) {
                    continue;
                }
                out.write(buffer, 0, n);
                data += n;
                if (peak(buffer, n) > SILENT_PEAK) {
                    lastSound = System.currentTimeMillis();
                }
                if (System.currentTimeMillis() - patched > PATCH_EVERY_MS) {
                    patch(out, data);
                    patched = System.currentTimeMillis();
                }
            }
            patch(out, data);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Skyblock Ultimate: the microphone recording stopped", e);
            running = false;
        } finally {
            Sound.close(line);
        }
    }

    private static void patch(RandomAccessFile out, long data) throws IOException {
        long end = out.getFilePointer();
        long size = Math.min(data, 0xFFFF_FFFFL - 36);
        out.seek(4);
        out.writeInt(Integer.reverseBytes((int) (36 + size)));
        out.seek(40);
        out.writeInt(Integer.reverseBytes((int) size));
        out.seek(end);
    }

    static int peak(byte[] pcm, int length) {
        int peak = 0;
        for (int i = 0; i + 1 < length; i += 2) {
            int sample = (short) ((pcm[i] & 0xff) | (pcm[i + 1] << 8));
            peak = Math.max(peak, Math.abs(sample));
        }
        return peak;
    }

    /** A 44-byte PCM WAV header for mono 16-bit sound with {@code dataBytes} of samples. */
    static byte[] header(int rate, long dataBytes) {
        long data = Math.min(dataBytes, 0xFFFF_FFFFL - 36);
        ByteBuffer b = ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[] {'R', 'I', 'F', 'F'}).putInt((int) (36 + data)).put(new byte[] {'W', 'A', 'V', 'E'});
        b.put(new byte[] {'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) 1);
        b.putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16);
        b.put(new byte[] {'d', 'a', 't', 'a'}).putInt((int) data);
        return b.array();
    }

    /**
     * Every Java Sound call in one place, so that a runtime without {@code java.desktop} fails with a
     * {@link LinkageError} when the player turns the microphone on, not when the mod loads.
     */
    private static final class Sound {
        private Sound() {
        }

        static Object open(float[] rates) throws IOException {
            javax.sound.sampled.LineUnavailableException last = null;
            for (float rate : rates) {
                javax.sound.sampled.AudioFormat format = new javax.sound.sampled.AudioFormat(rate, 16, 1, true, false);
                javax.sound.sampled.DataLine.Info info =
                        new javax.sound.sampled.DataLine.Info(javax.sound.sampled.TargetDataLine.class, format);
                if (!javax.sound.sampled.AudioSystem.isLineSupported(info)) {
                    continue;
                }
                try {
                    javax.sound.sampled.TargetDataLine line =
                            (javax.sound.sampled.TargetDataLine) javax.sound.sampled.AudioSystem.getLine(info);
                    line.open(format, (int) rate / 5 * 2);
                    return line;
                } catch (javax.sound.sampled.LineUnavailableException | SecurityException e) {
                    last = e instanceof javax.sound.sampled.LineUnavailableException l ? l : last;
                }
            }
            throw new IOException(last == null ? "no microphone found" : "microphone busy or blocked: "
                    + last.getMessage());
        }

        static int rate(Object line) {
            return (int) ((javax.sound.sampled.TargetDataLine) line).getFormat().getSampleRate();
        }

        static void start(Object line) {
            ((javax.sound.sampled.TargetDataLine) line).start();
        }

        static int read(Object line, byte[] buffer) {
            return ((javax.sound.sampled.TargetDataLine) line).read(buffer, 0, buffer.length);
        }

        static void close(Object line) {
            javax.sound.sampled.TargetDataLine l = (javax.sound.sampled.TargetDataLine) line;
            l.stop();
            l.close();
        }
    }
}
