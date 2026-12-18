package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatHistoryStoreTest {
    @TempDir Path dir;
    private final ChatHistoryScope scope = ChatHistoryScope.of(UUID.randomUUID(), "a", false, false);
    private final List<ChatHistoryEntry> data = List.of(new ChatHistoryEntry(42, "player", "",
            "{\"text\":\"§a\\n😀\"}", "§a\n😀"));
    private ChatHistoryStore store;

    @BeforeEach void setup() {
        store = new ChatHistoryStore(dir, Runnable::run, ignored -> {});
        store.save(scope, data);
    }

    @Test void roundTripAndDamage() throws Exception {
        var path = dir.resolve(scope.fileName());
        assertEquals(data, store.load(scope).join());
        Files.writeString(path, "bad\n" + Files.readAllLines(path).getLast() + "\n", StandardOpenOption.APPEND);
        assertEquals(List.of(data.getFirst(), data.getFirst()), store.load(scope).join());
        Files.writeString(path, Files.readString(path).replace("\"v\":1", "\"v\":2"));
        assertTrue(store.load(scope).join().isEmpty());
    }

    @Test void shortenedNameIsNotEnoughToRestore() {
        var other = new ChatHistoryScope(new UUID(scope.account().getMostSignificantBits(), 1), "a");
        assertEquals(scope.fileName(), other.fileName());
        assertTrue(store.load(other).join().isEmpty());
    }

    @Test void backupAndClear() throws Exception {
        store.save(scope, List.of());
        var path = dir.resolve(scope.fileName());
        Files.writeString(path, "damaged");
        assertEquals(data, store.load(scope).join());
        assertTrue(store.clear(scope).join());
        assertFalse(Files.exists(path));
        assertFalse(Files.exists(dir.resolve(scope.fileName() + ".bak")));
    }

    @Test void oldestEvicted() throws Exception {
        Files.setLastModifiedTime(dir.resolve(scope.fileName()), FileTime.fromMillis(1));
        for (int i = 0; i < 16; i++) store.save(new ChatHistoryScope(scope.account(), "host" + i), data);
        assertTrue(store.load(scope).join().isEmpty());
        try (var files = Files.list(dir)) {
            assertEquals(16, files.count());
        }
    }
}
