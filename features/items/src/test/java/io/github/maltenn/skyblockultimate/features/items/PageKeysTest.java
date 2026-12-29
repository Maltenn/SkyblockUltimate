package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys.Key;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PageKeysTest {
    private static MenuItem item(int slot, String id, String name, String... lore) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), 1, name, List.of(lore));
    }

    private static Menu menu(String type, String title, MenuItem... items) {
        return new Menu(type, title, Optional.empty(), 54, List.of(items));
    }

    private static void turns(Menu menu, Integer previous, Integer next) {
        assertEquals(previous == null ? OptionalInt.empty() : OptionalInt.of(previous), PageKeys.slot(Key.PREVIOUS_PAGE, menu));
        assertEquals(next == null ? OptionalInt.empty() : OptionalInt.of(next), PageKeys.slot(Key.NEXT_PAGE, menu));
    }

    /** Slots, items and lore as in the live recordings. */
    @Test
    void theRecordedMenus() {
        turns(menu("unknown", "(2/3) Pets", item(45, "arrow", "Previous Page", "Page 1"), item(53, "arrow", "Next Page", "Page 3"),
                item(48, "arrow", "Go Back")), 45, 53);
        turns(menu("unknown", "Auctions Browser",
                item(46, "arrow", "Previous Page", "(2/743)", "", "Right-Click to skip!", "Click to turn page!"),
                item(53, "arrow", "Next Page", "(2/743)", "", "Right-Click to skip!", "Click to turn page!")), 46, 53);
        turns(menu("unknown", "Ender Chest (1/9)", item(7, "player_head", "Next Page →"),
                item(8, "player_head", "Last Page »")), null, 7);
        turns(menu("unknown", "Jumbo Backpack (Slot #2)", item(5, "player_head", "« First Page"),
                item(6, "player_head", "← Previous Page")), 6, null);
    }

    @Test
    void onlyAButtonThatIsSurelyOne() {
        // The Storage overview: these open a page, they do not turn one.
        turns(menu("unknown", "Storage", item(9, "player_head", "Ender Chest Page 1")), null, null);
        // Two alike, another item, another wording.
        turns(menu("unknown", "Odd", item(1, "arrow", "Next Page"), item(2, "arrow", "Next Page")), null, null);
        turns(menu("unknown", "Odd", item(1, "paper", "Next Page"), item(2, "arrow", "Next Page Please"),
                item(3, "arrow", "Previous Page →"), item(4, "player_head", "Next Page")), null, null);
        // A renamed arrow of the player's own, in a chest or a backpack.
        for (String chest : List.of("Chest", "Large Chest")) turns(menu("unknown", chest, item(3, "arrow", "Next Page")), null, null);
        turns(menu("storage_chest", "Anything", item(3, "arrow", "Next Page")), null, null);
        turns(menu("unknown", "Ender Chest (1/9)", new MenuItem(20, "minecraft:arrow", Optional.of("ARROW"), 1, "Next Page",
                List.of()), item(7, "player_head", "Next Page →")), null, 7);
    }

    @Test
    void offUntilAskedAndOnlyOnSkyBlock(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var feature = new GeneratedModule().modules().iterator().next().features().stream()
                .filter(f -> f.id().equals(PageKeys.ID)).findFirst().orElseThrow();
        assertEquals(RulesRating.GREY, feature.rating());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.ticks(5);
        assertTrue(game.services().menuKeys().isEmpty());
        game.kernel().settings().set(Setting.toggle("items.page_keys.enabled", false), true);
        game.kernel().features().refresh();
        game.ticks(5);
        assertFalse(game.services().menuKeys().isEmpty());
        game.accept(new Facts.Location("lobby1", "MAIN", null, null, null));
        game.ticks(5);
        assertTrue(game.services().menuKeys().isEmpty());
        assertEquals(List.of(), game.errors());
    }
}
