package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.HubPatterns;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HubSelectorTest {
    @Test
    void bothTitles() {
        var catalog = new PatternCatalog();
        MenuTypes.register(catalog);
        for (String title : List.of("SkyBlock Hub Selector", "Skyblock Hub Selector")) {
            assertEquals("hub_selector", MenuTypes.recognise(catalog, title).orElseThrow().type());
        }
    }

    private static Optional<SlotDecoration> read(String... lines) {
        return HubSelector.mark(List.of(lines), HubPatterns.PLAYERS.compiled(), HubPatterns.HERE.compiled(), 20, 90);
    }

    @Test
    void extremesOnlyAndCurrentMarkSurvivesStackedIcons() {
        var full = read("Players: 60/60").orElseThrow();
        assertEquals("60", full.text().orElseThrow());
        assertTrue(full.highlight().isPresent());
        assertEquals(full.highlight(), read("Players: 54/60").orElseThrow().highlight());
        var empty = read("Players: 0/80").orElseThrow();
        assertEquals("0", empty.text().orElseThrow());
        assertTrue(empty.highlight().isPresent());
        assertNotEquals(full.highlight(), empty.highlight());
        assertEquals(empty.highlight(), read("Players: 16/80").orElseThrow().highlight());
        var here = read("Already connected!", "Players: 17/80").orElseThrow();
        assertEquals("*17", here.text().orElseThrow());
        assertTrue(here.highlight().isEmpty());
    }

    @Test
    void unreadableOrAmbiguous() {
        for (String bad : List.of("?", "1/0", "61/60", "999999999999/60", "54/60 players")) {
            assertTrue(read("Players: " + bad).isEmpty());
        }
        assertTrue(read("Players: 54/60", "Players: 55/60").isEmpty());
        assertTrue(read("Already connected!").isEmpty());
    }
}
