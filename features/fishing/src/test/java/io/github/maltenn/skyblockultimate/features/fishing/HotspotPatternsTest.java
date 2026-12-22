package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class HotspotPatternsTest {
    @Test
    void catalog() {
        var catalog = new PatternCatalog();
        catalog.observed("Feesh HotspotNametagLoadedPublisher.kt, Skysoft FishingHotspotDetector.kt", HotspotPatterns.TAG);
        catalog.observed("SkyOcean HotspotAPI.kt HotspotType", HotspotPatterns.BONUS, HotspotPatterns.SHARD);
        assertEquals(HotspotPatterns.ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (var line : entry.declared().examples())
                assertTrue(catalog.compiled(entry.declared()).matcher(line).matches(), line);
        }
    }

    @Test
    void statsAndRejects() {
        assertEquals("fishing_speed", HotspotRead.parse("+15☂ Fishing Speed").stat());
        assertEquals("sea_creature_chance", HotspotRead.parse("+5\uE021 Sea Creature Chance").stat());
        assertEquals("double_hook", HotspotRead.parse("+2⚓ Double Hook Chance").stat());
        assertEquals("treasure", HotspotRead.parse(" +1.5% Treasure Chance ").stat());
        assertEquals("trophy", HotspotRead.parse("+5 Trophy Fish Chance").stat());
        assertEquals(HotspotRead.parse("+5 Trophy Chance"), HotspotRead.parse("+5♔ Trophy Fish Chance"));
        assertEquals("Lord Jawbus Shard", HotspotRead.parse("Chance of Lord Jawbus Shard").label());
        assertEquals("shard", HotspotRead.parse("+2x Chance of Bayou Shard").stat());
        for (String text : List.of("• +5 Fishing Speed", "Grants +2.5 Fishing Speed when", "Chance of Bayou"))
            assertSame(HotspotRead.Bonus.UNKNOWN, HotspotRead.parse(text));
        for (String text : List.of("[Lv5] Frog Man 50/50❤", "Hotspot Talisman"))
            assertFalse(HotspotPatterns.TAG.compiled().matcher(text).matches());
    }
}
