package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WikiTitlesTest {
    static ItemKeyPressed hover(String name, Map<String, Object> data) {
        return new ItemKeyPressed("wiki", ItemReader.read(data, name, List.of(), 1), name, List.of(),
                Optional.of("Menu"));
    }

    private static String title(String name, Map<String, Object> data) {
        return WikiTitles.resolve(hover(name, data), id -> Optional.empty()).orElseThrow().title();
    }

    @Test
    void catalogAndFallbackKeepDisplayQuery() {
        var data = Map.<String, Object>of("id", "HYPERION", "modifier", "heroic");
        var event = hover("§6Heroic  Hyperion ✪✪✪✪✪➎", data);
        var expected = new WikiTitles.WikiTarget("Hyperion", "Hyperion");
        assertEquals(expected, WikiTitles.resolve(event, id -> Optional.of("Hyperion")).orElseThrow());
        assertEquals(expected, WikiTitles.resolve(event, id -> Optional.empty()).orElseThrow());
        assertEquals(new WikiTitles.WikiTarget("Hyperion", "Local Name"),
                WikiTitles.resolve(hover("Local Name x64", data), id -> Optional.of("Hyperion")).orElseThrow());
    }

    @Test
    void petsAndBooks() {
        assertEquals("Golden Dragon Pet", title("[Lvl 100] Golden Dragon", Map.of()));
        assertEquals("Bee Pet", title("[Lvl 1] [Skin] Bee", Map.of()));
        assertEquals("Bee Pet", title("Bee", Map.of("id", "PET",
                "petInfo", Map.of("type", "BEE", "tier", "COMMON"))));
        assertEquals("Ultimate Wise Enchantment", book(Map.of("ultimate_wise", 5)));
        // The name in the game, not the id. Source: NotEnoughUpdates-REPO items.
        assertEquals("Looting Enchantment", book(Map.of("looting_new", 5)));
        assertEquals("Drain Enchantment", book(Map.of("syphon", 5)));
        assertEquals("Bane of Arthropods Enchantment", book(Map.of("bane_of_arthropods", 5)));
        assertEquals("Turbo-Cacti Enchantment", book(Map.of("turbo_cactus", 5)));
        assertEquals("Sharpness Enchantment", book(Map.of("sharpness", 5)));
        assertEquals("Enchanted Book", book(Map.of("sharpness", 5, "looting", 3)));
    }

    private static String book(Map<String, Integer> enchants) {
        return title("Enchanted Book", Map.of("id", "ENCHANTED_BOOK", "enchantments", enchants));
    }

    @Test
    void theOldWikiNamesAnEnchantmentAlone() {
        assertEquals("Looting", plain("looting_new"));
        assertEquals("Wisdom (Enchantment)", plain("ultimate_wisdom"));
        assertEquals("Bee Pet", WikiTitles.resolve(hover("[Lvl 1] Bee", Map.of()), id -> Optional.empty())
                .orElseThrow().plain());
    }

    private static String plain(String enchant) {
        return WikiTitles.resolve(hover("Enchanted Book", Map.of("id", "ENCHANTED_BOOK", "enchantments",
                Map.of(enchant, 1))), id -> Optional.empty()).orElseThrow().plain();
    }

    @Test
    void iconsAndFillers() {
        for (String name : List.of("Close", "Go Back", " ", "Glass Pane", "Gray Stained Glass Pane",
                "Next Page", "Previous Page")) {
            assertTrue(WikiTitles.resolve(hover(name, Map.of()), Optional::of).isEmpty());
        }
        assertTrue(WikiTitles.resolve(hover("Menu", Map.of("id", "SKYBLOCK_MENU")), Optional::of).isEmpty());
        assertEquals("Mayor", title("Election Booth Opens", Map.of()));
        assertEquals("Mayor", title("Election Over!", Map.of()));
        assertEquals("Zoo", title("Bonus Zoo", Map.of()));
        assertEquals("Wheat Crystal", title("✔ Wheat Crystal (1/5) x64", Map.of()));
    }
}
