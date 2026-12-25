package io.github.maltenn.skyblockultimate.core.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The saves of one store, on the background writer or on the calling thread, never out of order: an
 * older save still waiting in the queue cannot overwrite a newer one written at shutdown. Content that
 * could not be written (a full disk, a file another program holds) is kept and tried again with the
 * next save and at shutdown.
 *
 * <p>A file that {@link #read} could not use (another program holds it, a newer version of the mod wrote it,
 * it is damaged) may be all the player has. The first save renames it to {@code <name>.broken} instead of
 * replacing it.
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
    /** Files that are there and were not used. */
    private final Set<Path> unread = ConcurrentHashMap.newKeySet();

    /** @param failed told about each write that did not work, on the writing thread */
    public SaveSlot(Executor io, Consumer<Exception> failed) {
        this(io, failed, AtomicFiles::write);
    }

    public SaveSlot(Executor io, Consumer<Exception> failed, Writer writer) {
        this.writer = Objects.requireNonNull(writer);
        this.io = Objects.requireNonNull(io);
        this.failed = Objects.requireNonNull(failed);
    }

    /**
     * {@link AtomicFiles#read}, and remembers a file that is there but was not used.
     *
     * @return the newest valid content, or empty if neither the file nor its backup is usable
     */
    public Optional<byte[]> read(Path file, Predicate<byte[]> isValid) throws IOException {
        IOException held = null;
        try {
            byte[] content = Files.readAllBytes(file);
            if (isValid.test(content)) {
                unread.remove(file);
                return Optional.of(content);
            }
            unread.add(file);
        } catch (NoSuchFileException none) {
            unread.remove(file);
        } catch (IOException e) {
            unread.add(file);
            held = e;
        }
        Optional<byte[]> backup = AtomicFiles.read(AtomicFiles.backupOf(file), isValid);
        if (backup.isEmpty() && held != null) {
            throw held;
        }
        return backup;
    }

    /** Whether the last {@link #read} found this file and could not use it. */
    public boolean unused(Path file) {
        return unread.contains(file);
    }

    /** Renames a file {@link #read} did not use, so no save replaces it. Returns its new place, or null for none. */
    public Path setAside(Path file) throws IOException {
        if (!unread.contains(file)) {
            return null;
        }
        Path to = file.resolveSibling(file.getFileName() + ".broken");
        for (int i = 2; Files.exists(to); i++) {
            to = file.resolveSibling(file.getFileName() + ".broken-" + i);
        }
        try {
            Files.move(file, to);
        } catch (NoSuchFileException gone) {
            to = null;
        }
        unread.remove(file);
        return to;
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
                    setAside(file);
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
