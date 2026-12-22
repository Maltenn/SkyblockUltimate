package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.core.price.PriceService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HistoryUrlsTest {
    private static Optional<HistoryUrls.Target> hover(String name, Map<String, Object> data) {
        var event = WikiTitlesTest.hover(name, data);
        return HistoryUrls.resolve(event, event.item().map(PriceService::key).orElse(""));
    }

    private static void path(String expected, Optional<HistoryUrls.Target> target) {
        assertEquals("https://sky.coflnet.com/" + expected, target.orElseThrow().link().uri().toString());
    }

    @Test
    void exactItems() {
        var sword = hover("§6Heroic Hyperion ✪✪✪", Map.of("id", "hyperion", "modifier", "heroic"));
        path("item/HYPERION", sword);
        assertEquals("Hyperion", sword.orElseThrow().name());
        path("item/PET_GOLDEN_DRAGON", hover("[Lvl 200] [122✦] Golden Dragon", Map.of("id", "PET",
                "petInfo", Map.of("type", "GOLDEN_DRAGON", "tier", "LEGENDARY"))));
        path("item/ENCHANTMENT_ULTIMATE_WISE_5", hover("Ultimate Wise V", Map.of("id", "ENCHANTED_BOOK",
                "enchantments", Map.of("ultimate_wise", 5))));
    }

    @Test
    void nameFallbacks() {
        path("api/mod/open/Ender%20Dragon", hover("[Lvl 100] Ender Dragon", Map.of()));
        path("api/mod/open/Blood%20Rune", hover("Blood Rune x64", Map.of("id", "RUNE")));
        path("api/mod/open/Speed", hover("Speed (1/5)", Map.of("id", "POTION", "potion", "speed")));
        path("api/mod/open/Caf%C3%A9%27s%20%2F%3F%23%25%26%2B", hover("Café's /?#%&+", Map.of()));
        path("api/mod/open/Sword", hover("Sword", Map.of("id", "../BAD")));
    }

    @Test
    void ignored() {
        for (String name : List.of("", " ", "Next Page", "Filler", "Glass Pane", "Close")) {
            assertTrue(hover(name, Map.of()).isEmpty());
        }
        assertTrue(hover("Decor", Map.of("id", "RED_STAINED_GLASS_PANE")).isEmpty());
        assertTrue(hover("Enchanted Book", Map.of("id", "ENCHANTED_BOOK")).isEmpty());
        assertTrue(hover("Enchanted Book", Map.of("id", "ENCHANTED_BOOK",
                "enchantments", Map.of("sharpness", 5, "looting", 3))).isEmpty());
    }

    private static Optional<HistoryUrls.Target> search(String title) {
        return HistoryUrls.resolve(new ItemKeyPressed("history", Optional.empty(), "", List.of(),
                Optional.of(title)), "");
    }

    @Test
    void searchPages() {
        path("api/mod/open/aspect%20of%20the%20dr", search("Auctions: \"aspect of the dr"));
        path("api/mod/open/sugoma", search("Auctions: \"\"sugoma\"\""));
        assertTrue(search("Auctions: \"\"").isEmpty());
        assertTrue(search("Chest").isEmpty());
    }
}
