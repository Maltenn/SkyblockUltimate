package io.github.maltenn.skyblockultimate.core.dialogue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcHeardTest {
    @TempDir
    private Path dir;
    private final List<String> problems = new ArrayList<>();
    private int writes;

    private NpcHeard load() {
        return new NpcHeard(dir.resolve("npc-heard.json"), task -> {
            writes++;
            task.run();
        }, problems::add);
    }

    @Test
    void aLineIsNewsOnceAlsoTomorrow() {
        NpcHeard heard = load();
        assertFalse(heard.knows("Jon", "Come back in 3 minutes!"));
        heard.remember("Jon", List.of("Come back in 3 minutes!"));
        heard.remember("Jon", List.of("Come back in 1,200 minutes!"));
        assertEquals(1, writes, "a number is no news");
        NpcHeard tomorrow = load();
        assertTrue(tomorrow.knows("Jon", "Come back in 2 minutes!"));
        assertFalse(tomorrow.knows("Jon", "Come back in 2 hours!"));
        assertFalse(tomorrow.knows("Jacob", "Come back in 2 minutes!"));
        assertEquals(List.of(), problems);
    }

    @Test
    void theFileStaysSmallAndABrokenOneIsNoTrouble() throws Exception {
        NpcHeard heard = load();
        heard.remember("Jon", IntStream.range(0, NpcHeard.LIMIT + 1).mapToObj(i -> "a".repeat(i % 100) + "b".repeat(i / 100) + "c").toList());
        assertFalse(heard.knows("Jon", "c"), "the oldest went");
        Files.writeString(dir.resolve("npc-heard.json"), "{\"lines\": 3");
        assertFalse(load().knows("Jon", "bc"));
    }
}
