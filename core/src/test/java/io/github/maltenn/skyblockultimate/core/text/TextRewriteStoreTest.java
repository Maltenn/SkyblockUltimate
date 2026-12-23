package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Rule;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TextRewriteStoreTest {
    @TempDir Path folder;

    @Test void separateAccountsAndDamagedCopy() throws IOException {
        var store = new TextRewriteStore(folder, Runnable::run, ignored -> {});
        UUID account = UUID.randomUUID();
        store.account(account);
        var rule = new Rule("A", "B", true, false, Set.of(Place.CHAT), true);
        assertThrows(IllegalArgumentException.class, () -> store.save(Collections.nCopies(101, rule)));
        store.save(Collections.nCopies(100, rule));
        store.account(UUID.randomUUID());
        assertTrue(store.rules().isEmpty());
        store.account(account);
        assertEquals(100, store.rules().size());
        store.save(List.of(rule));
        Path file = folder.resolve(account + ".json");
        Files.writeString(file, "[{}]");
        store.account(account);
        assertTrue(store.rules().isEmpty());
        try (var paths = Files.list(folder)) {
            assertEquals("[{}]", Files.readString(paths.filter(p -> p.toString().contains(".damaged-"))
                    .findFirst().orElseThrow()));
        }
    }
}
