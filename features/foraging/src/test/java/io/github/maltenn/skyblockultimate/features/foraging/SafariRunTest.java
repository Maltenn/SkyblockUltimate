package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class SafariRunTest {
    @Test void eventsNotShards() {
        var run = new SafariRun();
        assertTrue(run.capture(" Strongarm"));
        assertFalse(run.capture("strongarm "));
        assertTrue(run.caught("STRONGARM"));
        assertEquals(1, run.kinds());
        assertEquals(2, run.captures());
        assertEquals(1204L, SafariRun.sidebar(List.of("Captured Mobs: 1,204")));
        assertNull(SafariRun.sidebar(List.of("Captured Mobs: " + "9".repeat(30))));
    }
}
