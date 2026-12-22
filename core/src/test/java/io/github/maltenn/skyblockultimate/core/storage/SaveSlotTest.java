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
}
