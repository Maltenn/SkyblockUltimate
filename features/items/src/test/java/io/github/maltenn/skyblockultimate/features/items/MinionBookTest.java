package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.features.items.MinionCosts.Requirement;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MinionBookTest {
    @Test
    void restoreOnlyValidEntriesAndForgetOldest(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, InstantSource.system());
        var tracker = game.services().trackers().tracker(Id.of("items.minion_helper"));
        var book = new MinionBook(tracker);
        for (int i = 0; i <= 128; i++) {
            String name = "Example " + i;
            book.learn(new Requirement(name, 2, "COAL", "Coal", 64, i));
            book.merge(CraftedMinionsTest.page(1, name, "✔ Tier I", "✖ Tier II"));
        }
        var restored = new MinionBook(tracker);
        assertEquals(book.learned(), restored.learned());
        assertEquals(book.crafted().icons(), restored.crafted().icons());
        assertTrue(restored.crafted().seen().isEmpty());
        assertEquals(128, restored.learned().size());
        assertEquals(128, restored.crafted().uniqueCrafts());
        assertTrue(tracker.label("req.example_0").isEmpty());
        assertTrue(tracker.label("crafted.example_0").isEmpty());
        tracker.setLabel("req.example_1", "broken");
        tracker.setLabel("crafted.example_2", "Example 2\t3\t1");
        restored = new MinionBook(tracker);
        assertEquals(127, restored.learned().size());
        assertEquals(127, restored.crafted().uniqueCrafts());
        assertTrue(MinionCodec.requirement("Snow\t2\t\tCoal\t-1\t0").isEmpty());
        var ready = new Requirement("Snow", 2, "", "", 0, 10);
        assertEquals(ready, MinionCodec.requirement(MinionCodec.encode(ready)).orElseThrow());
    }
}
