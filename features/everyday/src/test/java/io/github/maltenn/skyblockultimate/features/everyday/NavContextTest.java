package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NavContextTest {
    private final NavPatterns matcher = new NavPatterns();
    private final NavContext defaults = new NavContext(true, true, true, 14);

    private String current(String type, String title) {
        var menu = new Menu(type, title, Optional.empty(), 54, List.of());
        return defaults.buttons(NavDefaults.DEFAULTS, Optional.of(menu), "rift", matcher).stream()
                .filter(b -> b.state() == State.CURRENT).map(b -> b.id()).findFirst().orElse("");
    }

    @Test void hidesTheIslandYouAreOnByItsLiveMode() {
        var home = List.of(new NavBook("").find("home"));
        assertTrue(defaults.buttons(home, Optional.empty(), "dynamic", matcher).isEmpty());
        assertEquals(1, defaults.buttons(home, Optional.empty(), "hub", matcher).size());
    }

    @Test void customIslandListsAcceptModeOrId() {
        var only = new NavButton("x", "X", "minecraft:stone", "x", false, java.util.Set.of(), java.util.Set.of(), "",
                java.util.Set.of("private_island"), java.util.Set.of("dwarven_mines"));
        assertEquals(1, defaults.buttons(List.of(only), Optional.empty(), "dynamic", matcher).size());
        assertTrue(defaults.buttons(List.of(only), Optional.empty(), "hub", matcher).isEmpty());
        var hide = new NavButton("y", "Y", "minecraft:stone", "y", false, java.util.Set.of(), java.util.Set.of(), "",
                java.util.Set.of(), java.util.Set.of("dwarven_mines"));
        assertTrue(defaults.buttons(List.of(hide), Optional.empty(), "mining_3", matcher).isEmpty());
    }

    @Test void wholeTitlesAndTypes() {
        assertEquals("pets", current("pets", "Pets (1/3)"));
        for (String title : List.of("Rift Storage (1/2)", "Ender Chest (2/9)", "Jumbo Backpack (Slot #2)"))
            assertEquals("storage", current("unknown", title));
        assertEquals("ah", current("unknown", "Auctions: \"New Year Cake\""));
        for (String title : List.of("Storage Data", "Sack of Sacks", "Auctions Browser", "Bazaar ➜ Farming"))
            assertEquals("", current("unknown", title));
    }

    @Test void filtersBeforeLimit() {
        var book = new NavBook("");
        var garden = List.of(book.find("garden"));
        assertTrue(defaults.buttons(garden, Optional.empty(), "garden", matcher).isEmpty());
        assertTrue(defaults.buttons(garden, Optional.empty(), "hub", matcher).getFirst().confirm());
        var all = new NavContext(false, true, false, 4);
        assertFalse(all.buttons(garden, Optional.empty(), "garden", matcher).getFirst().confirm());
        assertEquals(4, all.buttons(book.buttons(), Optional.empty(), "hub", matcher).size());
        var filtered = new NavBook(NavCommand.run(NavCommand.run("", "only pets hub garden", KeyShare::risk).saved(),
                "hide pets hub", KeyShare::risk).saved());
        for (String island : List.of("garden", "hub", "rift")) {
            var shown = defaults.buttons(filtered.buttons(), Optional.empty(), island, matcher);
            assertEquals(island.equals("garden"), shown.stream().anyMatch(b -> b.id().equals("pets")));
            assertTrue(shown.stream().allMatch(b -> b.state() == State.NORMAL));
        }
    }
}
