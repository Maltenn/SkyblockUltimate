package io.github.maltenn.skyblockultimate.core.storage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * The saves of one store, on the background writer or on the calling thread, never out of order: an
 * older save still waiting in the queue cannot overwrite a newer one written at shutdown. Content that
 * could not be written (a full disk, a file another program holds) is kept and tried again with the
 * next save and at shutdown.
 */
public final class SaveSlot {
    /** Puts the content on disk; {@link AtomicFiles#write} unless a store has to look at the file first. */
    @FunctionalInterface
    public interface Writer {
        void write(Path file, byte[] content) throws IOException;
    }

    private final Executor io;
    private final Consumer<Exception> failed;
    private final Writer writer;
    /** The newest content of each file that is not on disk yet. */
    private final Map<Path, byte[]> waiting = new LinkedHashMap<>();
    /** Held while writing, so two threads never write at the same time. */
    private final Object writing = new Object();

    /** @param failed told about each write that did not work, on the writing thread */
    public SaveSlot(Executor io, Consumer<Exception> failed) {
        this(io, failed, AtomicFiles::write);
    }

    public SaveSlot(Executor io, Consumer<Exception> failed, Writer writer) {
        this.writer = Objects.requireNonNull(writer);
        this.io = Objects.requireNonNull(io);
        this.failed = Objects.requireNonNull(failed);
    }

    /** Saves in the background. */
    public void later(Path file, byte[] content) {
        put(file, content);
        io.execute(this::flush);
    }

    /** Saves before it returns, together with everything still waiting. */
    public void now(Path file, byte[] content) {
        put(file, content);
        flush();
    }

    /** Tries again in the background what could not be written, if anything. */
    public void retry() {
        synchronized (waiting) {
            if (waiting.isEmpty()) return;
        }
        io.execute(this::flush);
    }

    /** Writes everything that is still waiting before it returns. */
    public void flush() {
        synchronized (writing) {
            Map<Path, byte[]> batch;
            synchronized (waiting) {
                batch = new LinkedHashMap<>(waiting);
                waiting.clear();
            }
            for (Path file : new ArrayList<>(batch.keySet())) {
                try {
                    writer.write(file, batch.get(file));
                } catch (IOException | RuntimeException e) {
                    synchronized (waiting) {
                        waiting.putIfAbsent(file, batch.get(file));
                    }
                    failed.accept(e);
                }
            }
        }
    }

    private void put(Path file, byte[] content) {
        synchronized (waiting) {
            waiting.put(Objects.requireNonNull(file), Objects.requireNonNull(content));
        }
    }
}
