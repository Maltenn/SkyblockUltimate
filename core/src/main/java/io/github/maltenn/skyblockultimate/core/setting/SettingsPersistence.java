package io.github.maltenn.skyblockultimate.core.setting;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Keeps a {@link SettingsStore} and its file in step: loads at startup and saves a short while
 * after the last change, off the client thread, crash-safe.
 *
 * <p>All methods run on the client thread; only the file write itself is handed to the executor.
 */
public final class SettingsPersistence {
    /** Ticks without further changes before a save starts (two seconds). */
    public static final int SAVE_DELAY_TICKS = 40;

    public enum LoadResult {
        /** No file yet: a new player. */
        FRESH,
        LOADED,
        /** The file was damaged and the previous version was used. */
        LOADED_FROM_BACKUP,
        /** Neither file nor backup was readable. Defaults apply; the damaged file is kept aside. */
        UNREADABLE
    }

    private final SettingsStore store;
    private final Path file;
    private final Executor io;
    private final Consumer<String> problems;
    private final SaveSlot saves;
    private boolean dirty;
    private int quietTicks;

    /**
     * @param io runs file writes, one at a time and in order (a single background thread)
     * @param problems receives a message when loading or saving goes wrong
     */
    public SettingsPersistence(SettingsStore store, Path file, Executor io, Consumer<String> problems) {
        this.store = Objects.requireNonNull(store);
        this.file = Objects.requireNonNull(file);
        this.io = Objects.requireNonNull(io);
        this.problems = Objects.requireNonNull(problems);
        saves = new SaveSlot(this.io, e -> this.problems.accept("Settings could not be saved: " + e));
        store.onUserChange(() -> {
            dirty = true;
            quietTicks = 0;
        });
    }

    /** Reads the file into the store. Call once at startup, before features start. */
    public LoadResult load() {
        try {
            if (!Files.exists(file) && !Files.exists(AtomicFiles.backupOf(file))) {
                return LoadResult.FRESH;
            }
            Optional<byte[]> main = readIfReadable(file);
            Optional<byte[]> content = main.isPresent() ? main : readIfReadable(AtomicFiles.backupOf(file));
            if (main.isEmpty()) {
                AtomicFiles.keepBeforeWriting(file);
            }
            if (content.isEmpty()) {
                keepAside();
                problems.accept("Settings could not be read and were reset to defaults. The old file was kept as "
                        + brokenFile().getFileName());
                return LoadResult.UNREADABLE;
            }
            store.loadJson(new String(content.get(), UTF_8));
            if (main.isEmpty()) {
                problems.accept("The settings file was damaged; the previous version was restored");
                return LoadResult.LOADED_FROM_BACKUP;
            }
            return LoadResult.LOADED;
        } catch (IOException e) {
            problems.accept("Settings could not be read: " + e);
            return LoadResult.UNREADABLE;
        }
    }

    /** Call once per client tick. Starts a save when changes have settled. */
    public void tick() {
        if (dirty && ++quietTicks >= SAVE_DELAY_TICKS) {
            saves.later(file, takeSnapshot());
        }
    }

    /** Saves pending changes now, on the calling thread. For shutdown. */
    public void flush() {
        if (dirty) {
            saves.now(file, takeSnapshot());
        } else {
            saves.flush();
        }
    }

    public boolean hasUnsavedChanges() {
        return dirty;
    }

    public Path file() {
        return file;
    }

    private byte[] takeSnapshot() {
        dirty = false;
        quietTicks = 0;
        return store.toJson().getBytes(UTF_8);
    }

    /** A file that cannot be read (another program holds it) counts as a damaged one: the backup is next. */
    private static Optional<byte[]> readIfReadable(Path path) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(path);
        } catch (IOException e) {
            return Optional.empty();
        }
        return SettingsStore.isReadable(new String(bytes, UTF_8)) ? Optional.of(bytes) : Optional.empty();
    }

    private Path brokenFile() {
        return AtomicFiles.brokenOf(file);
    }

    private void keepAside() throws IOException {
        if (Files.exists(file)) {
            Files.copy(file, brokenFile(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
