package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class DevicePatternsTest {
    @Test
    void catalogueEvidence() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin ArrowsDevice.kt", DevicePatterns.ACTIVE);
        var entry = catalog.entries().iterator().next();
        assertEquals(Confidence.OBSERVED, entry.confidence());
        assertEquals("Odin ArrowsDevice.kt", entry.source());
        assertTrue(catalog.compiled(DevicePatterns.ACTIVE).matcher("Active").matches());
    }

    @Test
    void exactTags() {
        for (String name : List.of("Active", "Inactive", "Inactive Terminal", "Not Activated",
                "Active Terminal", "Activated", "")) {
            for (String pad : List.of("", "  ", "\uE123 ", " \uE124")) {
                assertEquals(name.equals("Active"),
                        DevicePatterns.ACTIVE.compiled().matcher(pad + name + pad).matches());
            }
        }
    }
}
