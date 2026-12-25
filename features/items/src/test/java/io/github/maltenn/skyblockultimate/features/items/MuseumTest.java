package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;

class MuseumTest {
    private static final ValueKey<Long> MISSING = ValueKey.of("items.museum_missing", Long.class);
    private ReplayHarness game;
    private final List<Map<String, Object>> events = new ArrayList<>();

    private void profile(int number) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + number), false));
    }

    private void warp(String mode) {
        game.accept(new Facts.Location("mini" + mode, "SKYBLOCK", null, mode, null));
        profile(1);
    }

    private boolean page(boolean donated) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Museum ➜ Weapons"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, donated ? "minecraft:stick" : "minecraft:gray_dye",
                donated ? "X" : null, 1, GameText.of("Sword"), List.of()))));
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(120, 60);
        panels.drawList().replay(canvas);
        return canvas.toString().contains("Missing");
    }

    private void home(String percent) {
        game.accept(new Facts.MenuOpened(2, GameText.of("Your Museum"), 54));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(10, "minecraft:stick", null, 1,
                GameText.of("Weapons"), List.of(GameText.of("Items Donated: " + percent + "%"))))));
    }

    private boolean tip(boolean flagged) {
        var item = new SkyblockItem("X", Optional.empty(), "Sword", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
                flagged ? Map.of("donated_museum", true) : Map.of());
        return game.services().tooltips().lines(item).stream().anyMatch(line -> line.text().startsWith("Museum:"));
    }

    /** A page read less than a minute before a warp was lost with the restarted feature. */
    @Test void pageReadJustBeforeAWarpIsKept(@TempDir Path folder) {
        start(folder);
        assertTrue(page(false), game.errors().toString());
        game.warp("mini9", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1L, game.session().values().get(MISSING).orElseThrow());
        assertTrue(tip(false));
        assertTrue(events.isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void start(Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(ItemUpgrades.class, new ItemUpgrades() {
            public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
            public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            public Optional<String> previousTier(String id) { return Optional.empty(); }
            public List<MuseumEntry> museumEntries() { return MuseumChainsTest.ITEMS; }
        });
        game.prices().name("X", "Sword").lowestBin("X", 120);
        warp("hub");
        game.services().triggers().listen(Id.of("items.museum_donated"), events::add);
    }

    @Test void profilesWarpsAndFlags(@TempDir Path folder) {
        start(folder);
        var values = game.session().values();
        assertTrue(page(false), game.errors().toString());
        assertEquals(1L, values.get(MISSING).orElseThrow());
        game.ticks(1200);
        for (String mode : List.of("dynamic", "mining_3")) {
            warp(mode);
            assertTrue(tip(false), game.errors().toString());
            assertTrue(page(false));
            assertTrue(events.isEmpty());
        }
        assertFalse(tip(true));
        assertEquals(1, events.size());
        assertFalse(page(true));
        assertEquals(0L, values.get(MISSING).orElseThrow());
        assertEquals(120.0, values.get(ValueKey.of("items.museum_value", Double.class)).orElseThrow());
        var categories = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.museum_category_complete"), categories::add);
        home("37.5");
        warp("hub");
        home("100");
        assertTrue(categories.isEmpty());
        home("37.5");
        home("100");
        home("100");
        assertEquals(List.of(Map.of("category", "Weapons")), categories);
        profile(2);
        assertTrue(values.get(MISSING).isEmpty());
        profile(1);
        assertEquals(0L, values.get(MISSING).orElseThrow());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private Optional<String> sell(boolean flagged) {
        var item = new SkyblockItem("X", Optional.empty(), "Sword", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
                flagged ? Map.of("donated_museum", true) : Map.of());
        return game.services().itemGuard().check(item, ItemGuard.Action.SELL);
    }

    @Test void asksOnceBeforeAMissingItemIsSold(@TempDir Path folder) {
        start(folder);
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("items.protection.enabled", true), false);
        assertTrue(sell(false).isEmpty(), "page never seen");
        page(false);
        assertTrue(sell(true).isEmpty(), "donated");
        assertTrue(sell(false).orElse("").contains("Museum"), game.errors().toString());
        warp("dynamic");
        assertTrue(sell(false).isEmpty(), "asked once");
    }

    @Test void rowsSearchTheAuctionHouse(@TempDir Path folder) {
        start(folder);
        page(false);
        var panels = game.services().menuPanels();
        var found = new LinkedHashSet<PanelPart>();
        for (float y = 0; y < 60; y += 2) panels.partAt(20, y).ifPresent(found::add);
        assertEquals(1, found.size());
        assertEquals("ahs Sword", found.iterator().next().click().orElseThrow().command());
    }
}
