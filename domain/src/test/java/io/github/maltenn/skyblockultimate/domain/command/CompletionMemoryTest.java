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
}
