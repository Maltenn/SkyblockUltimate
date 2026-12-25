package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FilePlayerTest {
    @TempDir Path folder;
    private final LinkedBlockingQueue<String> results = new LinkedBlockingQueue<>();

    private Path wav(String name, int rate) throws Exception {
        Path file = folder.toRealPath().resolve(name);
        var format = new AudioFormat(44100, 16, 1, true, false);
        try (var stream = new AudioInputStream(new ByteArrayInputStream(new byte[200]), format, 100)) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, file.toFile());
        }
        byte[] bytes = Files.readAllBytes(file);
        for (int i = 0; i < 4; i++) bytes[24 + i] = (byte) (rate >> 8 * i);
        return Files.write(file, bytes);
    }

    /** Refuses a sample rate of 0, as the real mixer does. */
    private static Clip clip() {
        return (Clip) Proxy.newProxyInstance(FilePlayerTest.class.getClassLoader(), new Class<?>[] {Clip.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("open") && ((AudioFormat) args[0]).getSampleRate() <= 0) {
                        throw new LineUnavailableException("format not supported");
                    }
                    return null;
                });
    }

    private String play(FilePlayer player, Path file) throws InterruptedException {
        assertTrue(player.play(file, 1, 1, () -> results.add("started"), () -> results.add("failed")));
        return results.poll(10, TimeUnit.SECONDS);
    }

    @Test
    void anOddFileDoesNotTurnOffTheOthers() throws Exception {
        var player = new FilePlayer(folder.toRealPath(), Runnable::run, FilePlayerTest::clip);
        assertEquals("failed", play(player, wav("odd.wav", 0)));
        assertTrue(player.available());
        assertEquals("started", play(player, wav("good.wav", 44100)));
    }

    @Test
    void playsMp3() throws Exception {
        var player = new FilePlayer(folder.toRealPath(), Runnable::run, FilePlayerTest::clip);
        // One frame of silence, 32 kbit/s mono at 44.1 kHz, twice.
        byte[] clip = new byte[2 * 104];
        for (int at = 0; at < clip.length; at += 104) {
            clip[at] = (byte) 0xFF;
            clip[at + 1] = (byte) 0xFB;
            clip[at + 2] = 0x10;
            clip[at + 3] = (byte) 0xC0;
        }
        assertEquals("started", play(player, Files.write(folder.toRealPath().resolve("Ding.MP3"), clip)));
        assertEquals("failed", play(player, Files.write(folder.toRealPath().resolve("text.mp3"), "not sound".getBytes())));
        assertTrue(player.available());
    }

    @Test
    void aMissingDeviceTurnsThemOff() throws Exception {
        var player = new FilePlayer(folder.toRealPath(), Runnable::run, () -> {
            throw new LineUnavailableException("no device");
        });
        assertEquals("failed", play(player, wav("good.wav", 44100)));
        assertFalse(player.available());
    }
}
