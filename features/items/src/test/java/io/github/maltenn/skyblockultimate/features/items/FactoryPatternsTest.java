package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryPatterns.*;

class FactoryPatternsTest {
    @Test void recordingGuideFindsOptionalLinesOnlyInFactory() {
        var catalog = new ReplayHarness().session().patterns();
        var guide = new RecordingGuide(catalog, List.of());
        var lines = List.of(
                GameText.of("+231 Chocolate per second"),
                GameText.of("Requires 4B Chocolate this Prestige!"));
        var item = new SlotItem(3, "paper", null, 1,
                GameText.of("Chocolate Factory III"), lines);
        var items = new Facts.MenuContents(42, List.of(item));
        assertFalse(guide.accept(items, ignored -> {}));
        guide.accept(new Facts.MenuOpened(42,
                GameText.of("Chocolate Factory"), 54), ignored -> {});
        assertTrue(guide.accept(items, entry -> assertTrue(entry.optional())));
        assertTrue(guide.seen().containsAll(List.of(NEXT_RATE.key(), PRESTIGE_NEEDS.key())));
    }

    @Test void examples() throws IllegalAccessException {
        var catalog = new ReplayHarness().session().patterns();
        var preview = catalog.entries().stream().filter(e -> e.declared().key().equals(NEXT_RATE.key()))
                .findFirst().orElseThrow();
        assertEquals(Confidence.UNVERIFIED, preview.confidence());
        assertEquals("Skyblocker ChocolateFactorySolver.java, no example strings", preview.source());
        for (var field : FactoryPatterns.class.getDeclaredFields()) {
            if (field.getType() != TextPattern.class) continue;
            var p = (TextPattern) field.get(null);
            assertEquals(p.regex(), catalog.get(p).regex());
            for (String example : p.examples()) assertTrue(p.compiled().matcher(example).matches(), example);
        }
        for (String bad : new String[]{"Rabbit Barn CXC", "Rabbit Shrine XX", "Rabbit Hitman"})
            assertFalse(EMPLOYEE.compiled().matcher(bad).matches());
        for (String bad : new String[]{"Chocolate Factory Milestones", "Chocolate Production", "Rabbit Factions"})
            assertFalse(TIER.compiled().matcher(bad).matches());
        for (String bad : new String[]{"+854 Chocolate per second", "produce +230 Chocolate per second!"})
            assertFalse(TOTAL_RATE.compiled().matcher(bad).matches());
        assertFalse(UPGRADE.compiled().matcher("HIRE ➜ Rabbit Bro").matches());
        assertTrue(NEXT_RATE.compiled().matcher("+20 \uE001 Chocolate per second").matches());
        assertTrue(PRESTIGE_NEEDS.compiled().matcher("Requires 4B \uE001Chocolate this Prestige!").matches());
        assertEquals(245, FactoryRead.parseRoman("CCXLV"));
        assertEquals(250, FactoryRead.parseRoman("CCL"));
        assertEquals(-1, FactoryRead.parseRoman("IIII"));
    }
}
