package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class WormholePatternsTest {
    @Test
    void onlyTheWholePersonalMessage() {
        var catalog = new PatternCatalog();
        catalog.observed("Feesh WormholeGoneAlert.kt WORMHOLE_GONE_MESSAGE", WormholePatterns.CLOSED);
        for (var entry : catalog.entries()) assertEquals(Confidence.OBSERVED, entry.confidence());
        var pattern = catalog.compiled(WormholePatterns.CLOSED);
        assertTrue(pattern.matcher("Your Wormhole closed up...").matches());
        assertFalse(pattern.matcher("Your Wormhole closed up").matches());
        assertFalse(pattern.matcher("Alex: Your Wormhole closed up...").matches());
    }
}
