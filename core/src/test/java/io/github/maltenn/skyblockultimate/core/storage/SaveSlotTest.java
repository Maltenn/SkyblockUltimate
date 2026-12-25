package io.github.maltenn.skyblockultimate.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveSlotTest {
    @TempDir
    Path dir;

    private final Queue<Runnable> queue = new ArrayDeque<>();
    private final List<Exception> failures = new ArrayList<>();
    private final SaveSlot slot = new SaveSlot(queue::add, failures::add);

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void anOlderQueuedSaveNeverOverwritesANewerOne() throws IOException {
        Path file = dir.resolve("a.json");
        slot.later(file, bytes("old"));
        slot.now(file, bytes("new"));
        queue.forEach(Runnable::run);
        assertEquals("new", Files.readString(file));
    }

    @Test
    void flushWritesWhatTheWriterHasNotReached() throws IOException {
        Path file = dir.resolve("a.json");
        slot.later(file, bytes("queued"));
        assertFalse(Files.exists(file));
        slot.flush();
        assertEquals("queued", Files.readString(file));
    }

    @Test
    void aFailedSaveIsTriedAgain() throws IOException {
        Path blocked = Files.createFile(dir.resolve("folder"));
        Path file = blocked.resolve("a.json");
        slot.now(file, bytes("kept"));
        assertEquals(1, failures.size());
        Files.delete(blocked);
        slot.flush();
        assertEquals("kept", Files.readString(file));
        assertEquals(1, failures.size());
    }

    @Test
    void aFileThatWasNotReadIsKeptWhenItsPlaceIsNeeded() throws IOException {
        Path file = dir.resolve("a.json");
        Files.createDirectory(file); // reading it fails, as when another program holds the file
        assertThrows(IOException.class, () -> slot.read(file, content -> true));
        Files.delete(file);
        Files.writeString(file, "all the player has");
        slot.now(file, bytes("defaults"));
        slot.now(file, bytes("defaults 2"));
        assertEquals("defaults 2", Files.readString(file));
        assertEquals("all the player has", Files.readString(dir.resolve("a.json.broken")));

        Files.writeString(file, "from a newer version");
        assertTrue(slot.read(file, content -> new String(content, StandardCharsets.UTF_8).startsWith("defaults")).isPresent(), "the backup");
        slot.now(file, bytes("defaults 3"));
        assertEquals("from a newer version", Files.readString(dir.resolve("a.json.broken-2")));
        assertTrue(failures.isEmpty());
    }
}
