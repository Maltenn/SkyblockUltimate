package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.FireSalePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class FireSalePatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.add(HEADER, Confidence.VERIFIED, "live 2026-12-14, SkyHanni TabListRenderer.kt");
        catalog.add(STOCK, Confidence.VERIFIED, "live 2026-12-14, Skyblocker FireSaleWidget.java");
        catalog.add(STARTS, Confidence.VERIFIED, "live 2026-12-17 hours, Skyblocker FireSaleWidget.java");
        catalog.observed("Skyblocker FireSaleWidget.java, hours only (other units unverified, no reference)", TIME);
        for (TextPattern pattern : new TextPattern[]{HEADER, STOCK, STARTS, TIME}) {
            var regex = catalog.compiled(pattern);
            for (String example : pattern.examples()) assertTrue(regex.matcher(example).matches(), example);
            for (String miss : new String[]{"Fire Sales", "Commissions:", "Mithril: 99,918",
                    "Goblin Slayer: 40%", "Starts soon", "Starts in: soon", "", "45h ago"}) {
                assertFalse(regex.matcher(miss).matches(), miss);
            }
        }
    }
}
