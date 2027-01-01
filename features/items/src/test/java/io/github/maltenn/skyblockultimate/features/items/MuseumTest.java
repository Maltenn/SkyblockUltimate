package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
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
    private List<MuseumEntry> catalog = MuseumChainsTest.ITEMS;
    private final List<Map<String, Object>> events = new ArrayList<>();

    private void profile(int number) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + number), false));
    }

    private void warp(String mode) {
        game.accept(new Facts.Location("mini" + mode, "SKYBLOCK", null, mode, null));
        profile(1);
    }

    private boolean page(boolean donated) {
        game.menuInTwoParts(1, "Museum ➜ Weapons", List.of(new SlotItem(10, donated ? "minecraft:stick" : "minecraft:gray_dye",
                donated ? "X" : null, 1, GameText.of("Sword"), List.of())));
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(120, 60);
        panels.drawList().replay(canvas);
        return canvas.toString().contains("Missing");
    }

    private void task(String progress) {
        game.menuInTwoParts(3, "Tasks ➜ Core", List.of(new SlotItem(10, "minecraft:book", null, 1,
                GameText.of("Museum Donations"), List.of(GameText.of(progress)))));
    }

    @Test void goalFollowsTaskAndClearsWithProfileOrCap(@TempDir Path folder) {
        start(folder);
        var values = game.session().values();
        var name = ValueKey.of("items.museum_goal", String.class);
        var left = ValueKey.of("items.museum_goal_xp", Long.class);
        page(false);
        assertTrue(values.get(left).isEmpty());
        task("716/3,698 XP");
        assertEquals("The Hex", values.get(name).orElseThrow());
        assertEquals(84L, values.get(left).orElseThrow());
        task("796/3,698 XP");
        page(false);
        var panels = game.services().menuPanels();
        var size = panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 120);
        assertTrue(size.width() <= 120);
        var canvas = new TextCanvas(120, 300);
        panels.drawList().replay(canvas);
        assertTrue(canvas.toString().contains("The Hex in 4 XP"), canvas.toString());
        profile(2);
        assertTrue(values.get(name).isEmpty());
        assertTrue(values.get(left).isEmpty());
        task("2,401/3,698 XP");
        assertEquals("Milestone 36", values.get(name).orElseThrow());
        task("3,600/3,698 XP");
        assertTrue(values.get(name).isEmpty());
        assertTrue(values.get(left).isEmpty());
    }

    private void home(String percent) {
        game.menuInTwoParts(2, "Your Museum", List.of(new SlotItem(10, "minecraft:stick", null, 1,
                GameText.of("Weapons"), List.of(GameText.of("Items Donated: " + percent + "%")))));
    }

    private boolean tip(boolean flagged) {
        return game.services().tooltips().lines(sword(flagged)).stream().anyMatch(line -> line.text().startsWith("Museum:"));
    }

    private static SkyblockItem sword(boolean flagged) {
        return new SkyblockItem("X", Optional.empty(), "Sword", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
                flagged ? Map.of("donated_museum", true) : Map.of());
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
            public List<MuseumEntry> museumEntries() { return catalog; }
        });
        game.prices().name("X", "Sword").lowestBin("X", 120);
        warp("hub");
        game.services().triggers().listen(Id.of("items.museum_donated"), events::add);
    }

    /** The inventory arrives before the profile id, and no new snapshot follows it. */
    @Test void inventoryReadBeforeTheProfileIdCounts(@TempDir Path folder) {
        start(folder);
        assertTrue(page(false));
        assertEquals(1L, game.session().values().get(MISSING).orElseThrow());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini9", "SKYBLOCK", null, "garden", null));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, sword(true))));
        profile(1);
        assertEquals(0L, game.session().values().get(MISSING).orElseThrow());
        assertTrue(events.isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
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

    private static SkyblockItem sword(boolean donated, String... lore) {
        return new SkyblockItem("X", Optional.empty(), "Sword", List.of(lore), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
                donated ? Map.of("donated_museum", true) : Map.of());
    }

    private Optional<String> sell(boolean flagged) {
        return game.services().itemGuard().check(sword(flagged), ItemGuard.Action.SELL);
    }

    @Test void asksOnceBeforeAMissingItemIsSold(@TempDir Path folder) {
        start(folder);
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("items.protection.enabled", true), false);
        page(false);
        assertTrue(sell(false).isEmpty(), "off by default");
        game.kernel().settings().set(Museum.GUARD, true);
        assertTrue(sell(true).isEmpty(), "donated");
        assertTrue(sell(false).orElse("").contains("Museum"), game.errors().toString());
        warp("dynamic");
        assertTrue(sell(false).isEmpty(), "asked once");
    }

    private List<PanelPart> coalPanel() {
        game.menuInTwoParts(1, "Museum ➜ Weapons", List.of(
                new SlotItem(10, "minecraft:gray_dye", null, 1, GameText.of("Sword"), List.of()),
                new SlotItem(11, "minecraft:gray_dye", null, 1, GameText.of("Enchanted Coal"), List.of())));
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var size = panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 120);
        assertTrue(size.width() <= 120);
        var found = new LinkedHashSet<PanelPart>();
        for (int y = 0; y < size.height(); y++) panels.partAt(20, y).ifPresent(found::add);
        return List.copyOf(found);
    }

    @Test void cheapestFollowsProgressAndProfileWithoutRecipeBook(@TempDir Path folder) {
        catalog = List.of(MuseumChainsTest.item("ENCHANTED_COAL", null, null), MuseumChainsTest.item("X", null, null));
        start(folder);
        CraftUnlockTest.withoutRecipeBook(game);
        var cheapest = ValueKey.of("items.museum_cheapest", String.class);
        var values = game.session().values();
        game.prices().name("ENCHANTED_COAL", "Enchanted Coal").bazaar("COAL", .5, .4)
                .lowestBin("ENCHANTED_COAL", 300);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        var unread = coalPanel().getFirst();
        assertTrue(unread.tip().orElseThrow().lore().contains("§7Check Coal III"));
        assertTrue(values.get(cheapest).orElseThrow().startsWith("Enchanted Coal"));
        CraftUnlockTest.mining(game);
        assertTrue(values.get(cheapest).orElseThrow().startsWith("Sword"));
        var bought = coalPanel().getLast();
        assertEquals("ahs Enchanted Coal", bought.click().orElseThrow().command());
        assertTrue(bought.tip().orElseThrow().lore().contains("§7Cheaper once unlocked: Coal III"));
        game.warp("mini9", "garden", "Apple", CraftUnlockTest.APPLE).ticks(2);
        assertEquals("ahs Enchanted Coal", coalPanel().getLast().click().orElseThrow().command());
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        var locked = coalPanel().getFirst();
        assertEquals("sbu recipe Enchanted Coal", locked.click().orElseThrow().command());
        assertTrue(locked.tip().orElseThrow().lore().contains("§7Needs Coal III"));
        assertTrue(values.get(cheapest).isEmpty());
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.MARKET);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        profile(2);
        assertTrue(coalPanel().getFirst().tip().orElseThrow().lore().contains("§7Check Coal III"));
        CraftUnlockTest.mining(game, "Coal III");
        assertFalse(coalPanel().getFirst().tip().orElseThrow().lore().toString().contains("Coal III"));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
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

    /** On Ironman the sell price to an NPC is no cost: the shop that sells the sword is. */
    @Test void withoutAMarketTheShopIsNamed(@TempDir Path folder) {
        catalog = List.of(MuseumChainsTest.item("ROGUE_SWORD", null, null), MuseumChainsTest.item("X", null, null));
        start(folder);
        game.prices().name("ROGUE_SWORD", "Rogue Sword").npc("ROGUE_SWORD", 10).npc("X", 3)
                .valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.menuInTwoParts(1, "Museum ➜ Weapons", List.of(
                new SlotItem(10, "minecraft:gray_dye", null, 1, GameText.of("Sword"), List.of()),
                new SlotItem(11, "minecraft:gray_dye", null, 1, GameText.of("Rogue Sword"), List.of())));
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(200, 80);
        panels.drawList().replay(canvas);
        String text = canvas.toString();
        assertTrue(text.contains("Sold by Weaponsmith") && text.contains("+4 XP · 100"), text);
        assertEquals("Rogue Sword · 100 · +4 XP", game.session().values()
                .get(ValueKey.of("items.museum_cheapest", String.class)).orElseThrow());
        var clicks = new LinkedHashSet<String>();
        for (float y = 0; y < 80; y += 2) panels.partAt(20, y).flatMap(PanelPart::click).ifPresent(c -> clicks.add(c.command()));
        assertEquals(Set.of("sbu area Weaponsmith"), clicks, "nothing to search for the one without a price");
        assertEquals(List.of(), game.errors());
    }

    private List<String> museumLines(String... lore) {
        return game.services().tooltips().lines(sword(false, lore)).stream().map(TooltipLine::text)
                .filter(text -> text.startsWith("Museum") || text.startsWith("Donating")).toList();
    }

    @Test void warnsBeforeADearItemIsBound(@TempDir Path folder) {
        start(folder);
        assertTrue(page(false));
        assertEquals(1, museumLines().size());
        game.prices().lowestBin("X", 420_000_000);
        assertEquals("Donating makes it soulbound · worth 420M", museumLines().getLast());
        warp("dynamic");
        assertEquals(2, museumLines().size());
        assertEquals(1, museumLines("* Co-op Soulbound *").size());
        game.kernel().settings().set(Museum.RESALE, 0L);
        assertEquals(1, museumLines().size());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    /** After a restart of the game the saved pages are there before the prices are. */
    @Test void theValueFollowsThePrices(@TempDir Path folder) {
        start(folder);
        var values = game.session().values();
        var worth = ValueKey.of("items.museum_value", Double.class);
        page(true);
        assertEquals(120.0, values.get(worth).orElseThrow());
        game.prices().lowestBin("X", 500);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(500.0, values.get(worth).orElseThrow());
        assertEquals(List.of(), game.errors());
    }

    /** Hypixel's item list can arrive after the profile did. */
    @Test void theSavedPagesWaitForTheItemList(@TempDir Path folder) {
        start(folder);
        page(false);
        catalog = List.of();
        game.warp("mini9", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        var values = game.session().values();
        assertTrue(values.get(MISSING).isEmpty());
        assertFalse(tip(false));
        catalog = MuseumChainsTest.ITEMS;
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(1L, values.get(MISSING).orElseThrow());
        assertTrue(tip(false));
        assertEquals(List.of(), game.errors());
    }

    @Test void thePanelTooltipAndOtherMenus(@TempDir Path folder) {
        start(folder);
        assertFalse(tip(false), "nothing is known before the Museum was opened");
        assertTrue(page(false));
        assertEquals("Sword · 120 · +4 XP", game.session().values()
                .get(ValueKey.of("items.museum_cheapest", String.class)).orElseThrow());
        game.kernel().settings().set(Museum.TOOLTIP, false);
        assertFalse(tip(false));
        game.kernel().settings().set(Museum.PANEL, false);
        assertFalse(page(false));
        game.kernel().settings().set(Museum.PANEL, true);
        home("37.5");
        // Another player's Museum teaches nothing about ours.
        game.accept(new Facts.MenuOpened(3, GameText.of("Alex's Museum"), 54));
        game.accept(new Facts.MenuContents(3, List.of(new SlotItem(10, "minecraft:stick", "X", 1,
                GameText.of("Sword"), List.of()))));
        assertEquals(1L, game.session().values().get(MISSING).orElseThrow());
        assertTrue(events.isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test void completeCategoriesAreGreen(@TempDir Path folder) {
        start(folder);
        for (String percent : List.of("99.5", "100")) {
            home(percent);
            var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            var mark = game.services().slotOverlays().menuSlotDecoration(menu.items().getLast(), menu);
            assertEquals(percent.equals("100") ? Museum.COMPLETE : Optional.empty(), mark);
        }
    }
}
