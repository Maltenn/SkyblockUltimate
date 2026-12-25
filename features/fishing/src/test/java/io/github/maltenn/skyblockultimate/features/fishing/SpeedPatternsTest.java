package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpeedPatternsTest {
    @Test
    void evidenceAndExamples() {
        var catalog = new PatternCatalog();
        for (var live : List.of(SpeedPatterns.TOTAL, SpeedPatterns.FLAT, SpeedPatterns.CAP, SpeedPatterns.CAP_ELSE)) {
            catalog.add(live, Confidence.VERIFIED, "live 2026-12-14, Your Stats Breakdown");
        }
        catalog.observed("SkyHanni SkyblockStat.kt", SpeedPatterns.TAB);
        assertEquals(SpeedPatterns.ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) for (String example : entry.declared().examples()) {
            assertTrue(entry.declared().compiled().matcher(example).matches(), example);
        }
    }

    @Test
    void otherLinesOfTheSameMenus() {
        for (String line : List.of("Stat Cap: 300\uE00C Fishing Speed", "The cap changes on some islands!",
                " +30\uE00C Fishing Speed", "Fishing Speed: +30", "Fishing Speed decreases the delay", " \uE022 Speed 400",
                "Adds up to: +76\uE00C Fishing Speed", "Fishing Speed Stat")) {
            for (var pattern : SpeedPatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches(), pattern.key() + " " + line);
        }
    }
}
