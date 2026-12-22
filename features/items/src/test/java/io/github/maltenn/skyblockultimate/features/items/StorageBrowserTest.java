package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StorageBrowserTest extends StorageReplay {
    @Test void enderOnlyPageNeverLeaksIntoBackpacks() {
        start();
        ClientMenus.Model[] open = new ClientMenus.Model[1];
        game.kernel().services().register(ClientMenus.class, (owner, model) -> {
            open[0] = model;
            return Optional.of(model::closed);
        });
        profile("Apple", 1);
        open("Ender Chest (1/9)", 27, diamonds(1));
        game.services().triggers().fire(Id.of("items.storage_open"), Map.of("query", ""));
        var browser = open[0];
        assertEquals("enderchest 1", browser.command(9).orElseThrow());
        for (String query : java.util.List.of("", "dia")) {
            game.services().menuSearch().set(query);
            browser.tick();
            browser.click(2, 0);
            assertTrue(browser.items().stream().noneMatch(item -> item.slot() >= 9));
            assertTrue(browser.command(7).isEmpty());
            assertTrue(browser.command(9).isEmpty());
            browser.click(1, 0);
            assertEquals("enderchest 1", browser.command(9).orElseThrow());
        }
        browser.closed();
        open("Storage", 27, icon(9, "ender_chest"));
        assertEquals(1, tabs().size());
        assertEquals("enderchest 1", tabs().getFirst().command());
        assertTrue(panel().contains("Diamond"));
    }

    @Test void mergedNavigationAndRift() {
        start();
        ClientMenus.Model[] open = new ClientMenus.Model[1];
        game.kernel().services().register(ClientMenus.class, (owner, model) -> {
            open[0] = model;
            return Optional.of(model::closed);
        });
        profile("Apple", 1);
        open("Jumbo Backpack (Slot #3)", 54, diamonds(1));
        open("Rift Storage (2/2)", 54, diamonds(2));
        game.services().triggers().fire(Id.of("items.storage_open"), Map.of("query", "diamond"));
        var model = open[0];
        assertEquals(6, model.rows());
        assertEquals("backpack 3", model.command(9).orElseThrow());
        var item = model.items().stream().filter(i -> i.slot() == 9).findFirst().orElseThrow();
        assertEquals(3, item.count());
        assertTrue(item.lore().contains("Backpack 3 ×1 · now"));
        model.click(3, 0);
        assertTrue(model.command(9).isEmpty());
        model.click(2, 0);
        assertEquals("backpack 3", model.command(9).orElseThrow());
        model.closed();
        game.services().triggers().fire(Id.of("items.storage_open"), Map.of("query", ""));
        model = open[0];
        assertTrue(model.command(7).isPresent());
        model.click(8, 0);
        assertTrue(model.command(7).isEmpty());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "rift", null));
        profile("Apple", 1);
        model.click(2, 0);
        assertTrue(model.command(9).isEmpty());
        assertTrue(model.items().stream().anyMatch(i -> i.lore().contains("Not in the Rift")));
    }
}
