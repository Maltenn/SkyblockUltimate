package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TerracottaLengthsTest {
    private TerracottaLengths lengths;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        lengths = new TerracottaLengths(game.services().trackers().tracker(Id.of("dungeons.terracotta")));
    }

    @Test
    void agreementIsInclusiveAndLocalToFloor() {
        assertEquals(0, lengths.estimate("F6"));
        lengths.save("F6", 1000);
        lengths.save("M6", 1000);
        assertEquals(0, lengths.estimate("F6"));
        lengths.save("F6", 1060);
        lengths.save("M6", 1061);
        assertEquals(1030, lengths.estimate("F6"));
        assertEquals(0, lengths.estimate("M6"));
        lengths.save("F6", 1050);
        lengths.save("F6", 300);
        assertEquals(1050, lengths.estimate("F6"));
    }

    @Test
    void oldestDropsOutAndNewerPairWinsTie() {
        for (long ticks : List.of(100L, 110L, 200L, 300L, 310L)) lengths.save("M6", ticks);
        assertEquals(305, lengths.estimate("M6"));
        lengths.save("M6", 400);
        lengths.save("M6", 500);
        lengths.save("M6", 600);
        lengths.save("M6", 700);
        assertEquals(0, lengths.estimate("M6"));
    }
}
