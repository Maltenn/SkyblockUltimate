package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.sound.Mp3;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import net.minecraft.client.sounds.JOrbisAudioStream;
import org.slf4j.LoggerFactory;

/** Local files only. The game thread hands off a path and a snapshot of the volume sliders. */
final class FilePlayer {
    private static final int LIMIT = 16 * 1024 * 1024;
    private record Key(Path path, long size, FileTime modified) {}
    private record Pcm(AudioFormat format, byte[] samples) {}

    /** Where a clip comes from: the sound device, or a test's stand-in. */
    interface Device {
        Clip clip() throws LineUnavailableException;
    }

    private final Path root;
    private final Executor client;
    private final Device device;
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), Thread.ofPlatform().daemon().name("sbu-audio-", 1).factory(),
            new ThreadPoolExecutor.DiscardPolicy());
    private final Semaphore slots = new Semaphore(4);
    private final AtomicBoolean disabled = new AtomicBoolean();
    private final LinkedHashMap<Key, Pcm> cache = new LinkedHashMap<>(16, 0.75f, true);
    private int bytes;

    FilePlayer(Path root, Executor client, Device device) {
        this.client = client;
        this.device = device;
        this.root = root.toAbsolutePath().normalize();
    }

    boolean available() { return !disabled.get(); }

    /** The picker's clip. A newer preview or a stop makes older numbers stale, also while they decode. */
    private Clip previewClip;
    private int previews;

    boolean preview(Path file, double volume, double pitch, Runnable failed) {
        int number;
        synchronized (this) {
            number = ++previews;
        }
        return play(file, volume, pitch, number, () -> { }, failed);
    }

    synchronized void stopPreview() {
        previews++;
        if (previewClip != null) previewClip.stop();
        previewClip = null;
    }

    boolean play(Path file, double volume, double pitch, Runnable started, Runnable failed) {
        return play(file, volume, pitch, 0, started, failed);
    }

    /** @param preview the preview's number, or 0 for an alert */
    private boolean play(Path file, double volume, double pitch, int preview, Runnable started, Runnable failed) {
        if (!available() || file == null || !root.equals(file.toAbsolutePath().normalize().getParent())) return false;
        if (volume == 0) return true;
        workers.execute(() -> {
            if (!available()) {
                client.execute(failed);
                return;
            }
            if (!slots.tryAcquire()) return;
            try {
                Pcm pcm = load(file.toAbsolutePath().normalize());
                if (preview == 0) {
                    start(pcm, volume, pitch);
                } else {
                    synchronized (this) {
                        if (preview != previews) {
                            slots.release();
                            return;
                        }
                        previewClip = start(pcm, volume, pitch);
                    }
                }
                client.execute(started);
            } catch (IOException | UnsupportedAudioFileException badFile) {
                slots.release();
                client.execute(failed);
            } catch (RuntimeException | LinkageError | LineUnavailableException noDevice) {
                slots.release();
                if (disabled.compareAndSet(false, true)) {
                    LoggerFactory.getLogger(FilePlayer.class).warn("Local alert playback disabled", noDevice);
                }
                client.execute(failed);
            }
        });
        return true;
    }

    private Pcm load(Path path) throws IOException, UnsupportedAudioFileException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS) || !root.toRealPath().equals(root)) {
            throw new IOException("Unsafe sound folder");
        }
        var info = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!info.isRegularFile() || info.size() > 4 * 1024 * 1024) throw new IOException("Invalid sound file");
        Key key = new Key(path, info.size(), info.lastModifiedTime());
        synchronized (cache) {
            Pcm hit = cache.get(key);
            if (hit != null) return hit;
        }
        Pcm pcm;
        try {
            pcm = decode(path);
        } catch (RuntimeException damaged) {
            throw new IOException("Unreadable sound file", damaged);
        }
        if (pcm.samples.length == 0 || pcm.samples.length > LIMIT) throw new IOException("Invalid clip length");
        synchronized (cache) {
            if (!cache.containsKey(key)) {
                while (bytes + pcm.samples.length > LIMIT) bytes -= cache.pollFirstEntry().getValue().samples.length;
                cache.put(key, pcm);
                bytes += pcm.samples.length;
            }
        }
        return pcm;
    }

    private static Pcm decode(Path path) throws IOException, UnsupportedAudioFileException {
        try (var input = new BufferedInputStream(Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS))) {
            if (path.toString().toLowerCase(Locale.ROOT).endsWith(".ogg")) {
                try (var stream = new JOrbisAudioStream(input)) {
                    // Bound decompression even for a tiny, very long Vorbis file.
                    var data = new ByteArrayOutputStream();
                    while (data.size() <= LIMIT) {
                        var chunk = stream.read(65536);
                        if (!chunk.hasRemaining()) return new Pcm(stream.getFormat(), data.toByteArray());
                        byte[] block = new byte[chunk.remaining()];
                        chunk.get(block);
                        data.write(block);
                    }
                    throw new IOException("Clip too long");
                }
            }
            if (path.toString().toLowerCase(Locale.ROOT).endsWith(".mp3")) {
                var clip = Mp3.decode(input.readNBytes(4 * 1024 * 1024), LIMIT);
                return new Pcm(new AudioFormat(clip.rate(), 16, clip.channels(), true, false), clip.samples());
            }
            try (var wav = AudioSystem.getAudioInputStream(input)) {
                var source = wav.getFormat();
                if (source.getChannels() < 1 || source.getChannels() > 2) throw new IOException("Use mono or stereo");
                var format = new AudioFormat(source.getSampleRate(), 16, source.getChannels(), true, false);
                if (!AudioSystem.isConversionSupported(format, source)) throw new IOException("Unsupported WAV");
                try (var pcm = AudioSystem.getAudioInputStream(format, wav)) {
                    return new Pcm(format, pcm.readNBytes(LIMIT + format.getFrameSize()));
                }
            }
        }
    }

    private Clip start(Pcm pcm, double volume, double pitch) throws IOException, LineUnavailableException {
        AudioFormat format = pcm.format;
        AudioFormat pitched = new AudioFormat((float) (format.getSampleRate() * pitch), 16,
                format.getChannels(), true, format.isBigEndian());
        // Software gain works even when the mixer has no MASTER_GAIN control.
        byte[] samples = pcm.samples.clone();
        var buffer = ByteBuffer.wrap(samples).order(format.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i + 1 < samples.length; i += 2) buffer.putShort(i, (short) (buffer.getShort(i) * volume));
        Clip clip = device.clip();
        try {
            clip.open(pitched, samples, 0, samples.length);
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                    slots.release();
                }
            });
            clip.start();
            return clip;
        } catch (LineUnavailableException | RuntimeException refused) {
            // There is a device, but not for this file's format, such as a sample rate of 0. Other files still play.
            clip.close();
            throw new IOException("Unplayable sound format", refused);
        } catch (LinkageError failure) {
            clip.close();
            throw failure;
        }
    }
}
