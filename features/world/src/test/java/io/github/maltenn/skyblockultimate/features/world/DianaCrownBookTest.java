package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DianaCrownBookTest {
    @Test
    void termOnlyMovesForward(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(1750000000000L));
        var tracker = game.services().trackers().tracker(Id.of("diana_crown"));
        var book = new DianaCrownBook(tracker);
        tracker.setLabel("term_coins", "many");
        assertEquals(0, book.coins());
        book.add(501, new DianaCrownWatch.Gain(300, true, true));
        var loaded = new DianaCrownBook(tracker);
        loaded.advance(500);
        assertEquals(300, loaded.coins());
        assertEquals(1, loaded.maxed());
        loaded.advance(502);
        assertEquals(0, loaded.coins());
        assertEquals(300, loaded.lastTerm());
        assertEquals(0, loaded.maxed());
        assertEquals(1, loaded.totalMaxed());
        assertEquals(300, tracker.total("coins"));
        assertEquals(300, tracker.session("coins"));
    }
}
