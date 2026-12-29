package io.github.maltenn.skyblockultimate.domain.fact;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.InstantSource;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

/**
 * Writes live captures ({@code /sbu capture}, docs/guides/capture.md): the lines of a recording, compressed, in files of
 * about half an hour. Meant to run for whole evenings, so the client thread only hands facts over; turning them into text,
 * compressing and writing happen on a thread of its own. A crash costs the last seconds at most. The oldest files go once
 * all of them together pass a limit.
 */
public final class CaptureFile {
    /** Facts that may wait for the disk. More than a minute of a busy island. */
    static final int WAITING = 20_000;
    private static final long FLUSH_MILLIS = 5_000;
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    /** Only names of our own are ever deleted. */
    private static final Pattern OURS = Pattern.compile("\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d(-\\d+)?\\.jsonl\\.gz");

    private final Path folder;
    private final long limitBytes;
    private final InstantSource clock;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "SkyblockUltimate capture");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private final AtomicInteger waiting = new AtomicInteger();
    private volatile String problem;

    // Client thread.
    private boolean open;
    private long since;
    private long dropped;

    // Writer thread.
    private OutputStream out;
    private long flushed;

    public CaptureFile(Path folder, long limitBytes, InstantSource clock) {
        this.folder = folder;
        this.limitBytes = limitBytes;
        this.clock = clock;
    }

    public Path folder() {
        return folder;
    }

    public boolean isOpen() {
        return open;
    }

    /** Milliseconds since this file began. */
    public long age() {
        return open ? clock.millis() - since : 0;
    }

    /** Facts left out because the disk did not keep up. */
    public long dropped() {
        return dropped;
    }

    /** Why the last file ended early, once; null when all is well. */
    public String takeProblem() {
        String said = problem;
        if (said != null) problem = null;
        return said;
    }

    /** Begins a file, after ending the one before. */
    public void start() {
        stop();
        open = true;
        since = clock.millis();
        String name = LocalDateTime.ofInstant(clock.instant(), ZoneId.systemDefault()).format(NAME);
        writer.execute(() -> {
            try {
                Files.createDirectories(folder);
                tidy();
                Path file = folder.resolve(name + ".jsonl.gz");
                for (int n = 2; Files.exists(file); n++) file = folder.resolve(name + "-" + n + ".jsonl.gz");
                out = new GZIPOutputStream(Files.newOutputStream(file), 1 << 14, true);
                flushed = clock.millis();
            } catch (IOException | RuntimeException e) {
                fail(e);
            }
        });
    }

    public void add(long tick, Fact fact) {
        if (!open) return;
        if (waiting.get() >= WAITING) {
            dropped++;
            return;
        }
        var timed = new TimedFact(tick, fact, clock.millis());
        waiting.incrementAndGet();
        writer.execute(() -> {
            waiting.decrementAndGet();
            if (out == null) return;
            try {
                out.write((FactCodec.encode(timed) + "\n").getBytes(StandardCharsets.UTF_8));
                long now = clock.millis();
                if (now - flushed >= FLUSH_MILLIS) {
                    out.flush();
                    flushed = now;
                }
            } catch (IOException | RuntimeException e) {
                fail(e);
            }
        });
    }

    public void stop() {
        if (!open) return;
        open = false;
        writer.execute(this::close);
    }

    /** Ends the file when the game quits: the writer is a daemon thread and would lose the end of it. */
    public void shutdown() throws InterruptedException {
        stop();
        writer.shutdown();
        writer.awaitTermination(5, TimeUnit.SECONDS);
    }

    private void fail(Exception e) {
        problem = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        close();
    }

    private void close() {
        if (out == null) return;
        try {
            out.close();
        } catch (IOException e) {
            if (problem == null) problem = String.valueOf(e.getMessage());
        }
        out = null;
    }

    private void tidy() throws IOException {
        List<Path> files;
        try (Stream<Path> all = Files.list(folder)) {
            files = all.filter(f -> OURS.matcher(f.getFileName().toString()).matches()).sorted().toList();
        }
        long total = 0;
        for (Path file : files.reversed()) {
            total += Files.size(file);
            if (total > limitBytes) {
                try {
                    Files.delete(file);
                } catch (IOException inUse) {
                    // Somebody is reading it: the next file tries again.
                }
            }
        }
    }
}
