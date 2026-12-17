package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class SecretHistoryTest {
    @Test
    void floorRecordsAndDamagedLabels(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH));
        var tracker = game.services().trackers().tracker(Id.of("dungeons.secrets"));
        var history = new SecretHistory(tracker);
        assertTrue(history.average("e").isEmpty());
        assertFalse(history.record("e", 0));
        assertTrue(history.record("e", 2));
        assertFalse(history.record("e", 2));
        assertFalse(history.record("m7", 30));
        for (int i = 0; i <= 20; i++) history.record("f7", i);
        assertEquals("20,19,18,17,16,15,14,13,12,11,10,9,8,7,6,5,4,3,2,1", tracker.label("f7.history").orElseThrow());
        assertEquals(10.5, history.average("f7").orElseThrow());
        assertEquals(30, history.best("m7").orElseThrow());
        assertEquals(25, tracker.total("runs"));
        assertEquals(210, tracker.total("secrets_f7"));
        tracker.setLabel("e.history", "4,junk,-1,8");
        tracker.setLabel("e.best", "oops");
        assertEquals(6, history.average("e").orElseThrow());
        assertFalse(history.record("e", 3));
        assertEquals(3, history.best("e").orElseThrow());
    }
}
