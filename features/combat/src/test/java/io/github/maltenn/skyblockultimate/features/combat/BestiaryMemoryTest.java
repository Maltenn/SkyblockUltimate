package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;

class BestiaryMemoryTest {
    @Test
    void profilesAndDamage(@TempDir Path folder) {
        var store = ReplayHarness.withServices(folder, () -> Instant.EPOCH).services().trackers();
        store.setProfile(Optional.of("a"));
        var tracker = store.tracker(Id.of("bestiary"));
        var memory = new BestiaryMemory(tracker);
        Family f = BestiaryPageTest.page("Bestiary ➜ End", BestiaryPageTest.item(5, "Bob's; Bat V",
                "Kills: 20", "Overall Progress: 50%", "20/40")).orElseThrow().families().getFirst();
        memory.merge(f, true);
        memory.milestone(320);
        memory.reload();
        assertEquals(f, memory.get(f.key()));
        var line = BestiaryTab.read(List.of("Bob's; Bat VI: 30/35")).getFirst();
        assertEquals(10, memory.tab(line, 2).leftToMax().orElseThrow());
        assertEquals(30, memory.merge(f, true).kills());
        assertEquals(30, memory.tab(BestiaryTab.read(List.of("Bob's; Bat IV: 5/10")).getFirst(), 3).kills());
        assertEquals(30, memory.tab(BestiaryTab.read(List.of("Bob's; Bat VII: MAX")).getFirst(), 4).kills());
        store.setProfile(Optional.of("b"));
        memory.reload();
        assertTrue(memory.all().isEmpty());
        assertTrue(memory.milestone().isEmpty());
        store.setProfile(Optional.of("a"));
        memory.reload();
        assertEquals(320, memory.milestone().orElseThrow());
        assertTrue(memory.get(f.key()).complete());
        tracker.setLabel("family." + f.key(), "1;bad");
        memory.reload();
        assertTrue(memory.all().isEmpty());
        assertTrue(tracker.label("family." + f.key()).isEmpty());
    }
}
