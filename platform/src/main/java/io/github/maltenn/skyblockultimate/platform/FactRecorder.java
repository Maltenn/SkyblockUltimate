package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes every fact to a file while recording is on ({@code /sbu record}), in the format the test
 * kit replays. Encoding happens on the client thread; disk writes on a background thread.
 *
 * <p>Recordings contain whatever the game showed, including player names in chat, hover text and the tab
 * list. They stay on the player's computer; scrub names before committing one as a test fixture.
 */
final class FactRecorder {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final DateTimeFormatter FILE_NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final Path folder;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "SkyblockUltimate recorder");
        thread.setDaemon(true);
        return thread;
    });
    private BufferedWriter out;
    private Path file;
    private long count;

    FactRecorder(Path folder) {
        this.folder = folder;
    }

    boolean isRecording() {
        return out != null;
    }

    /** Starts a new recording file and returns its path. */
    Path start() throws IOException {
        if (out != null) {
            return file;
        }
        Files.createDirectories(folder);
        file = folder.resolve(LocalDateTime.now().format(FILE_NAME) + ".jsonl");
        out = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
        count = 0;
        return file;
    }

    void record(long tick, Fact fact) {
        if (out == null) {
            return;
        }
        String line = FactCodec.encode(new TimedFact(tick, fact));
        BufferedWriter target = out;
        count++;
        writer.execute(() -> {
            try {
                target.write(line);
                target.newLine();
            } catch (IOException e) {
                LOG.warn("Could not write to the recording", e);
            }
        });
    }

    /** Stops recording; returns the number of facts written. */
    long stop() {
        if (out == null) {
            return 0;
        }
        BufferedWriter target = out;
        out = null;
        writer.execute(() -> {
            try {
                target.close();
            } catch (IOException e) {
                LOG.warn("Could not close the recording", e);
            }
        });
        return count;
    }

    /** Finishes the file when the game quits: the writer is a daemon thread and would lose the end of it. */
    void shutdown() throws InterruptedException {
        stop();
        writer.shutdown();
        writer.awaitTermination(5, TimeUnit.SECONDS);
    }

    Path file() {
        return file;
    }
}
