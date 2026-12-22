package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class BridgePatternsTest {
    @Test
    void examplesMatchTheirCatalogueEntries() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni PlayerChatManager.kt", BridgePatterns.GUILD_LINE);
        catalog.unverified(BridgePatterns.BODY, BridgePatterns.LINK);
        for (var pattern : BridgePatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
            }
        }
    }

    @Test
    void ignoresPresenceOtherChannelsAndIncompleteBodies() {
        for (String line : List.of("Guild > Name left.", "Guild > Name joined.", "Party > Name: Alex: hello",
                "From Name: Alex: hello", "[VIP] Name: Alex: hello")) {
            assertFalse(BridgePatterns.GUILD_LINE.compiled().matcher(line).matches(), line);
        }
        for (String body : List.of("https://example.com", ": hi", "https: //example.com", "Alex: ",
                "visit HTTPS: //example.com", "Alex» hello", "Alex> hello", "x".repeat(33) + ": hi")) {
            assertFalse(BridgePatterns.BODY.compiled().matcher(body).matches(), body);
        }
    }
}
