package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NucleusLedgerTest {
    private final FixedPrices prices = new FixedPrices().name("B", "Rare Bundle").bazaar("B", 20, 10)
            .bazaar("ENCHANTMENT_FORTUNE_4", 110, 100).bazaar("ENCHANTMENT_LAPIDARY_1", 60, 50);
    private final NucleusLoot.Block block = new NucleusLoot.Block(List.of(new NucleusLoot.Item("Rare Bundle", 3),
            new NucleusLoot.Item("Enchanted Book (Lapidary I)", 1), new NucleusLoot.Item("Unknown", 1)),
            Map.of("mithril", 100L), 800, 2);

    @Test
    void quoteAndHover() {
        var ledger = NucleusLedger.quote(block, List.of(new NucleusCosts.Cost("Jungle Key", 1, 12, true)),
                prices, 0.5, List.of("ENCHANTMENT_FORTUNE_4"));
        assertEquals(230, ledger.loot());
        assertEquals(218, ledger.profit());
        assertTrue(ledger.partial());
        assertEquals("+218", ledger.net());
        String hover = ledger.hover(60);
        for (String line : List.of("4 cheaper items  80", "Jungle Key -12", "Unknown  no price", "Enchanted Book  no price",
                "ENCHANTMENT_FORTUNE_4  100", "Mithril Powder +100", "HotM XP +800")) assertTrue(hover.contains(line), hover);
        assertEquals("price unknown", NucleusLedger.quote(block, List.of(new NucleusCosts.Cost("Goblin Egg", 1, 0, false)),
                prices, 0, List.of()).net());
    }

    @Test
    void historyCountsRunsWithDropOnce(@TempDir Path folder) {
        var replay = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        var tracker = replay.kernel().services().get(Trackers.class).tracker(Id.of("mining_nucleus_profit"));
        var ledger = NucleusLedger.quote(block, List.of(new NucleusCosts.Cost("Precursor Apparatus", 1, 10, true)),
                prices, 0, List.of("ENCHANTMENT_FORTUNE_4", "ENCHANTMENT_FORTUNE_4"));
        ledger.recordTo(tracker, 90);
        assertEquals(1, tracker.total("drops.ENCHANTMENT_FORTUNE_4"));
        assertEquals(2, tracker.total("count.ENCHANTMENT_FORTUNE_4"));
        assertEquals(10, tracker.total("cost.sapphire"));
        assertEquals(1, tracker.total("unpriced.Unknown"));
        assertEquals(90, tracker.total("run_seconds"));
        assertEquals(100, tracker.total("powder.mithril"));
        assertEquals(800, tracker.total("hotm_xp"));
        NucleusLedger.quote(block, List.of(), prices, 0, List.of()).recordTo(tracker, 0);
        assertEquals("270", tracker.label("best").orElseThrow());
        assertEquals("80", tracker.label("last").orElseThrow());
        assertEquals(1, tracker.total("timed_runs"));
        NucleusLedger.quote(block, List.of(), prices, 3, List.of()).recordTo(tracker, 0);
        assertEquals("380", tracker.label("best").orElseThrow());
    }
}
