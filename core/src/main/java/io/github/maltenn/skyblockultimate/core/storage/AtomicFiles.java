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
import java.util.function.Predicate;

/**
 * Crash-safe file writing for settings and stored data: a crash or power cut during a save must
 * never leave the player without their file. Call from a background worker, not the client thread.
 *
 * <p>Writing goes to a temporary file, is forced to disk, and then replaces the real file in one
 * step. The previous version is kept as {@code <name>.bak}.
 */
public final class AtomicFiles {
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
        if (Files.exists(file)) {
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
        Optional<byte[]> main;
        try {
            main = readIfValid(file, isValid);
        } catch (IOException unreadable) {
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
