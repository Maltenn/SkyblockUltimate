package io.github.maltenn.skyblockultimate.core.storage;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Crash-safe file writing for settings and stored data: a crash or power cut during a save must
 * never leave the player without their file. Call from a background worker, not the client thread.
 *
 * <p>Writing goes to a temporary file, is forced to disk, and then replaces the real file in one
 * step. The previous version is kept as {@code <name>.bak}. A file that {@link #read} could not use (damaged,
 * from a newer version, or held by another program) is never written over: it is kept as {@code <name>.broken}.
 */
public final class AtomicFiles {
    /** Files that are there but could not be used: the next write keeps them. */
    private static final Set<Path> UNUSABLE = ConcurrentHashMap.newKeySet();

    private AtomicFiles() {
    }

    public static void write(Path file, byte[] content) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = dir.resolve(file.getFileName() + ".tmp");
        try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            ByteBuffer buffer = ByteBuffer.wrap(content);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
            channel.force(true);
        }
        Path key = key(file);
        if (UNUSABLE.contains(key)) {
            // Copying it over the backup would lose the last good version, and the next write would lose this one.
            if (Files.exists(file)) {
                Files.move(file, brokenOf(file), StandardCopyOption.REPLACE_EXISTING);
            }
            UNUSABLE.remove(key);
        } else if (Files.exists(file)) {
            Files.copy(file, backupOf(file), StandardCopyOption.REPLACE_EXISTING);
        }
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Reads the file, falling back to the backup when the file is missing, cannot be read or {@code isValid}
     * rejects its content (for example because it does not parse).
     *
     * @return the newest valid content, or empty if neither the file nor its backup is usable
     */
    public static Optional<byte[]> read(Path file, Predicate<byte[]> isValid) throws IOException {
        return read(file, isValid, true);
    }

    /** As {@link #read}, for a file nobody would miss, such as a download: the next write replaces an unusable one. */
    public static Optional<byte[]> readExpendable(Path file, Predicate<byte[]> isValid) throws IOException {
        return read(file, isValid, false);
    }

    private static Optional<byte[]> read(Path file, Predicate<byte[]> isValid, boolean keep) throws IOException {
        Optional<byte[]> main;
        try {
            main = readIfValid(file, isValid);
            if (main.isPresent()) {
                UNUSABLE.remove(key(file));
            } else if (keep) {
                keepBeforeWriting(file);
            }
        } catch (IOException unreadable) {
            if (keep) {
                keepBeforeWriting(file);
            }
            Optional<byte[]> backup = readIfValid(backupOf(file), isValid);
            if (backup.isPresent()) {
                return backup;
            }
            throw unreadable;
        }
        return main.isPresent() ? main : readIfValid(backupOf(file), isValid);
    }

    /** Whether the content is a JSON object or list, the check for {@link #read} when nothing stricter is needed. */
    public static boolean isJson(byte[] content) {
        try {
            JsonElement root = JsonParser.parseString(new String(content, StandardCharsets.UTF_8));
            return root.isJsonObject() || root.isJsonArray();
        } catch (JsonParseException e) {
            return false;
        }
    }

    /** For a caller with its own reader: the next {@link #write} moves this file to {@link #brokenOf} first. */
    public static void keepBeforeWriting(Path file) {
        if (Files.exists(file)) {
            UNUSABLE.add(key(file));
        }
    }

    private static Path key(Path file) {
        return file.toAbsolutePath().normalize();
    }

    /** Where a file that could not be used is kept. */
    public static Path brokenOf(Path file) {
        return file.resolveSibling(file.getFileName() + ".broken");
    }

    public static Path backupOf(Path file) {
        return file.resolveSibling(file.getFileName() + ".bak");
    }

    private static Optional<byte[]> readIfValid(Path file, Predicate<byte[]> isValid) throws IOException {
        try {
            byte[] content = Files.readAllBytes(file);
            return isValid.test(content) ? Optional.of(content) : Optional.empty();
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
    }
}
