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

    private static Rule rule(String find, String replace, boolean whole, boolean matchCase) {
        return new Rule(find, replace, whole, matchCase, Set.of(Place.CHAT), true);
    }

    private TextRewriteStore active(Rule... rules) {
        var store = new TextRewriteStore(folder, Runnable::run, ignored -> {});
        store.account(UUID.randomUUID());
        store.save(List.of(rules));
        store.activate();
        return store;
    }

    @Test void theLongestMatchWinsAndAReplacementIsNotReadAgain() {
        var store = active(rule("rare", "common", false, false), rule("rare drop", "rare rare", false, false));
        assertEquals("rare rare! common pet", store.preview(Place.CHAT, "RARE DROP! Rare pet"));
        assertEquals("RARE DROP!", store.preview(Place.TAB, "RARE DROP!"), "only where the player asked for it");
    }

    @Test void wholeWordsAndCapitals() {
        var store = active(rule("cat", "dog", true, true), rule("\ud835\udd38", "A", true, false));
        assertEquals("dog cats concat dog-Cat cat_1 dog", store.preview(Place.CHAT, "cat cats concat cat-Cat cat_1 cat"));
        assertEquals("A x\ud835\udd38 A", store.preview(Place.CHAT, "\ud835\udd38 x\ud835\udd38 \ud835\udd38"));
        assertEquals("cat\u0301", store.preview(Place.CHAT, "cat\u0301"), "an accent belongs to the word");
    }

    @Test void aLineThatWouldGrowTooLongStaysAsItIs() {
        var store = active(rule("a", "b".repeat(128), false, false), rule("c", "d", false, false));
        assertEquals("b".repeat(128 * 64), store.preview(Place.CHAT, "a".repeat(64)));
        String tooLong = "a".repeat(65);
        assertEquals(tooLong, store.preview(Place.CHAT, tooLong));
        assertEquals("d".repeat(256), store.preview(Place.CHAT, "c".repeat(256)));
        assertEquals("c".repeat(257), store.preview(Place.CHAT, "c".repeat(257)));
        assertEquals("c" + " ".repeat(4096), store.preview(Place.CHAT, "c" + " ".repeat(4096)));
    }

    @Test void rememberedLinesFollowTheRules() {
        var store = active(rule("x", "y", false, false));
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < 300; i++) assertEquals("y" + i, store.preview(Place.CHAT, "x" + i));
        }
        store.save(List.of(rule("x", "z", false, false)));
        assertEquals("z299", store.preview(Place.CHAT, "x299"));
    }
}
