package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CompletionMemoryTest {
    @TempDir Path dir;

    private CompletionMemory memory(int days) {
        var clock = Clock.fixed(Instant.EPOCH.plus(Duration.ofDays(days)), ZoneOffset.UTC);
        return new CompletionMemory(dir.resolve("completions.json"), Runnable::run, clock, e -> fail(e));
    }

    @Test
    void profilesDecayCapAndRoundTrip() {
        var first = memory(0);
        first.record("a", "warp", "Garden");
        first.record("a", "warp", "garden");
        for (int i = 0; i <= 500; i++) first.record("b", "warp", "warp" + i);
        first.flush();
        var next = memory(7);
        next.load(Runnable::run);
        assertEquals(1.0, next.scores("a", "warp").get("garden"), 0.00001);
        assertEquals(500, next.names("b", "warp").size());
        assertFalse(next.names("b", "warp").contains("warp0"));
        assertFalse(next.names("b", "warp").contains("garden"));
        next.enabled(false);
        assertTrue(next.scores("a", "warp").isEmpty());
    }

    @Test
    void disabledDoesNotWrite() {
        var first = memory(0);
        first.enabled(false);
        first.record("a", "msg", "Name");
        first.flush();
        assertFalse(Files.exists(dir.resolve("completions.json")));
    }

    @Test
    void aDamagedFileIsNoMemoryAndTheBackupComesBack() throws Exception {
        var first = memory(0);
        first.record("a", "warp", "Garden");
        first.flush();
        first.record("a", "warp", "Hub");
        for (int i = 0; i < 40; i++) first.tick();
        first.flush();
        Path file = dir.resolve("completions.json");
        String good = Files.readString(file);
        assertTrue(good.contains("Hub"), "forty quiet ticks write it");
        for (String bad : java.util.List.of("", "null", "{", "{}", "[null]", good.substring(0, good.length() / 2),
                good.replace("\"profile\":\"a\"", "\"profile\":null"), good.replaceAll("\"count\":[0-9.]+", "\"count\":\"x\""))) {
            Files.writeString(file, bad);
            var next = memory(0);
            next.load(Runnable::run);
            assertEquals(java.util.List.of("Garden"), next.names("a", "warp"), bad);
        }
    }

    @Test
    void aClockSetBackKeepsTheCount() {
        var first = memory(30);
        first.record("a", "warp", "Garden");
        first.flush();
        var next = memory(0);
        next.load(Runnable::run);
        assertEquals(1.0, next.scores("a", "warp").get("garden"));
        next.record("a", "warp", "Garden");
        assertEquals(2.0, next.scores("a", "warp").get("garden"));
        next.record("a", "warp", " ");
        next.record(" ", "warp", "Hub");
        assertEquals(java.util.List.of("Garden"), next.names("a", "warp"));
        assertTrue(next.names(" ", "warp").isEmpty());
    }
}
