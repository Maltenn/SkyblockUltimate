package io.github.maltenn.skyblockultimate.api.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MenuItemPatternsTest {
    private static MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:stone", Optional.empty(), 1, name, List.of(lore));
    }

    private static Menu menu(String type, MenuItem... items) {
        return new Menu(type, "Test", Optional.empty(), 54, List.of(items));
    }

    @Test void theRarityLineIsTheLastOne() {
        assertEquals(Optional.of(Rarity.MYTHIC), MenuItemPatterns.rarity(List.of("RARE COSMETIC", "a MYTHIC DRILL a", "Click to craft!")));
        assertEquals(Optional.of(Rarity.MYTHIC), MenuItemPatterns.rarity(List.of(" a SHINY MYTHIC DUNGEON CHESTPLATE a ")));
        assertEquals(Optional.of(Rarity.COMMON), MenuItemPatterns.rarity(List.of("COMMON COMBAT SHARD (ID C9)")));
        assertEquals(Optional.of(Rarity.RARE), MenuItemPatterns.rarity(List.of("Rarity: RARE")));
        assertEquals(Optional.empty(), MenuItemPatterns.rarity(List.of("Click to craft!", "")));
        assertEquals(Optional.empty(), MenuItemPatterns.rarity(List.of()));
    }

    @Test void onlyFilledSuggestionSlotsCraft() {
        var coal = item(16, "Coal", "COMMON", "Click to craft!");
        assertTrue(MenuItemPatterns.suggestion(menu("craft_item"), coal));
        assertTrue(MenuItemPatterns.suggestion(menu("quick_crafting"), item(10, "Coal", "Click to craft!")));
        assertFalse(MenuItemPatterns.suggestion(menu("craft_item"), item(10, "Coal", "Click to craft!")), "a slot of the grid");
        assertFalse(MenuItemPatterns.suggestion(menu("craft_item"), item(16, "Quick Crafting Slot", "Click to craft!")));
        assertFalse(MenuItemPatterns.suggestion(menu("craft_item"), item(16, "Coal", "COMMON")));
        assertFalse(MenuItemPatterns.suggestion(menu("pets"), coal));
    }

    @Test void aVisitorWithASellLineIsNoShop() {
        var sell = item(49, "Sell Item", "them to this Shop!");
        assertTrue(MenuItemPatterns.shop(menu("unknown", item(10, "Coal"), sell)));
        assertTrue(MenuItemPatterns.shop(menu("unknown", item(49, "Coal", "COMMON", "Click to buyback!"))));
        assertFalse(MenuItemPatterns.shop(menu("unknown", sell, item(29, "Accept Offer"))), "the button may come after the sell slot");
        assertFalse(MenuItemPatterns.shop(menu("unknown", item(10, "Coal", "COMMON"))));
        assertFalse(MenuItemPatterns.shop(menu("unknown")));
    }
}
