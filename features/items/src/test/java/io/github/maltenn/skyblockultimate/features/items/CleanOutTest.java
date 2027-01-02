package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** /sbu clean from opening a backpack to the page, the player's own word and the marks in the menus. */
class CleanOutTest {
    private static final String PROFILE = "00000000-0000-0000-0000-00000000000";
    private static final long DAY = 86_400_000;
    private static final SkyblockItem SWORD = KitsTest.stack("ASPECT_OF_THE_END", "Aspect of the End", 1, "sword", "SWORD");
    private static final SkyblockItem ROD = KitsTest.stack("ROD_OF_THE_SEA", "Rod of the Sea", 1, "rod", "FISHING ROD");
    private static final SkyblockItem STAR = KitsTest.stack("SKYBLOCK_MENU", "SkyBlock Menu (Click)", 1, null, "");

    @TempDir Path folder;
    private ReplayHarness game;
    private RankedPage page;
    private long now = 1_000 * DAY;
    private int server;
    private ValuePublisher<SkyblockItem> hand;
    private List<SkyblockItem> held = List.of();

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream().filter(f ->
                Set.of("items.clean_out", "items.kits", "items.shopping_list").contains(f.id().value())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.services().setInventory(match -> held.stream().anyMatch(match));
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.prices().name("ASPECT_OF_THE_END", "Aspect of the End").lowestBin("ASPECT_OF_THE_END", 2_000_000)
                .averageBin("ASPECT_OF_THE_END", 2e6, 2e6).cleanBin("ASPECT_OF_THE_END", 2e6, 20)
                .name("ENCHANTED_COAL", "Enchanted Coal").bazaar("ENCHANTED_COAL", 1_010, 1_000)
                .name("ROTTEN_THING", "Rotten Thing").bazaar("ROTTEN_THING", 11, 10);
        warp(1);
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void warp(int profile) {
        game.warp("mini" + ++server, "hub", profile == 1 ? "Apple" : "Pear", PROFILE + profile);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        game.ticks(20);
    }

    private static SkyblockItem coal(int count) { return KitsTest.stack("ENCHANTED_COAL", "Enchanted Coal", count, null, "", "Words"); }

    private Menu open(String title, SkyblockItem... items) {
        var slots = new ArrayList<SlotItem>();
        for (int i = 0; i < items.length; i++) {
            slots.add(new SlotItem(9 + i, "minecraft:stick", items[i].id(), items[i].count(), GameText.of(items[i].name()),
                    items[i].lore().stream().map(GameText::of).toList()));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, slots));
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        game.services().menuPanels().update(new MenuContents(menu, List.of(items)), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 146);
        return menu.orElseThrow();
    }

    private void store(SkyblockItem... items) {
        open("Large Backpack (Slot #3)", items);
        game.accept(new Facts.MenuClosed(1));
        game.ticks(20);
    }

    private String clean(String input) {
        var reply = game.services().modCommands().run(("clean " + input).strip());
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private void look() {
        page = null;
        assertEquals("", clean(""));
        assertNotNull(page);
    }

    /** "group|name|reason" of a tab. */
    private List<String> rows(int tab) {
        return page.rows(tab).stream().map(row -> row.group() + "|" + row.name() + "|" + row.note()).toList();
    }

    private void press(int tab, int row, String label) {
        page.actions(page.rows(tab).get(row).id()).stream().filter(a -> a.label().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError(label)).local().orElseThrow().run();
    }

    private Settings settings() { return game.kernel().services().get(Settings.class); }

    private void use(SkyblockItem item, int days) {
        if (hand == null) hand = game.session().values().publish(SkyblockValues.HELD_ITEM);
        hand.set(item);
        for (int i = 0; i < days; i++) {
            now += DAY;
            game.ticks(20);
        }
    }

    @Test
    void countsOnlyTheSpareGauntletOnceAfterTax() {
        game.prices().npc("ENDER_GAUNTLET", 5000).bazaar("ESSENCE_DRAGON", 6000, 4000);
        store(KitsTest.stack("ENDER_GAUNTLET", "Ender Gauntlet", 1, "first", "GAUNTLET"),
                KitsTest.stack("ENDER_GAUNTLET", "Ender Gauntlet", 1, "second", "GAUNTLET"));
        look();
        assertEquals(List.of("Sacrifice at the Draconic Altar|Ender Gauntlet|You have another one"), rows(0));
        assertEquals(Format.coins(11850) + " coins · 1 slot", page.facts());
        press(0, 0, "Keep");
        assertEquals("", page.facts());
    }

    @Test
    void sortsABackpackAndAddsUpOnlyWhatCanGo() {
        store(SWORD, coal(64), coal(64), KitsTest.stack("ROTTEN_THING", "Rotten Thing", 64, null, "", "Words"));
        look();
        assertEquals(1, rows(0).size(), rows(0).toString());
        assertTrue(rows(0).getFirst().startsWith("Sell on the Bazaar|Enchanted Coal ×128|"), rows(0).toString());
        assertEquals("Backpack 3 · just now", page.rows(0).getFirst().price());
        assertEquals(List.of("|Aspect of the End|No use seen yet"), rows(1));
        assertTrue(page.facts().endsWith(" coins · 2 slots"), page.facts());
        assertTrue(page.summary().toString().contains("+1 smaller"), page.summary().toString());
        var main = page.actions(page.rows(0).getFirst().id()).getLast();
        assertTrue(main.main());
        assertEquals("backpack 3", main.command().orElseThrow().command());
        assertFalse(page.details(page.rows(1).getFirst().id()).isEmpty());
        // Watched for long enough, with another item in the hand.
        use(ROD, 14);
        look();
        assertEquals("List on the Auction House|Aspect of the End|Not used in 14 days of playing", rows(0).getFirst());
        assertEquals("Backpack 3 · 14d ago", page.rows(0).getFirst().price());
        assertEquals(RankedPage.State.UNKNOWN, page.rows(0).getFirst().state(), "seen long ago");
        use(SWORD, 1);
        look();
        assertEquals(1, rows(0).size());
        assertTrue(rows(2).contains("|Aspect of the End|Used today"), rows(2).toString());
    }

    @Test
    void saysWhenPricesAreMissingOrOld() {
        look();
        assertTrue(page.summary().toString().contains("No prices yet"), page.summary().toString());
        store(coal(64));
        look();
        assertFalse(page.summary().toString().contains("No prices yet"), page.summary().toString());
        game.prices().bazaarUpdated(Instant.ofEpochMilli(now - 5 * 3_600_000)).binUpdated(Instant.ofEpochMilli(now - 3 * DAY));
        String text = page.summary().toString();
        assertTrue(text.contains("Bazaar prices 5h old") && text.contains("Auction prices 3d old"), text);
    }

    @Test
    void thePlayersWordHoldsPerProfileAndAfterAWarp() {
        store(SWORD, coal(64));
        settings().set(CleanOut.MIN_VALUE, 0L);
        look();
        press(0, 0, "Keep");
        press(1, 0, "Don't need it");
        assertEquals(List.of("List on the Auction House|Aspect of the End|You don't need it"), rows(0));
        assertEquals(List.of("|Enchanted Coal ×64|You keep it"), rows(2));
        warp(1);
        look();
        assertEquals(List.of("|Enchanted Coal ×64|You keep it"), rows(2));
        warp(2);
        store(coal(64));
        look();
        assertEquals(1, rows(0).size(), "another profile, another word");
        assertEquals(List.of(), rows(2));
        warp(1);
        look();
        press(0, 0, "Undo");
        assertEquals(List.of("|Aspect of the End|No use seen yet"), rows(1));
        press(2, 0, "Undo");
        assertEquals(1, rows(0).size());
    }

    @Test
    void whatIsPromisedStaysWithItsReason() {
        settings().set(CleanOut.MIN_VALUE, 0L);
        held = List.of(SWORD, STAR);
        game.ticks(20);
        assertTrue(game.services().modCommands().run("kit save zealots").done());
        held = List.of(STAR);
        store(SWORD, coal(64));
        look();
        assertTrue(rows(2).contains("|Aspect of the End|In your kit zealots"), rows(2).toString());
        game.prices().name("ENCHANTED_COAL_BLOCK", "Enchanted Block of Coal");
        for (int i = 0; i < 50 && game.kernel().services().get(Recipes.class).size() == 0; i++) {
            try { Thread.sleep(20); } catch (InterruptedException stop) { throw new AssertionError(stop); }
            game.ticks(1);
        }
        var bought = game.services().modCommands().run("buy Enchanted Block of Coal");
        assertTrue(bought.done(), bought.text());
        game.ticks(20);
        look();
        assertTrue(rows(2).contains("|Enchanted Coal ×64|For Enchanted Block of Coal"), rows(2).toString());
        game.services().modCommands().run("buy clear");
        settings().set(ItemLocks.LOCKED, "ENCHANTED_COAL");
        game.ticks(20);
        look();
        assertTrue(rows(2).contains("|Enchanted Coal ×64|Locked"), rows(2).toString());
        settings().set(ItemLocks.LOCKED, "");
        settings().set(StorageBrowser.TAGS, "ENCHANTED_COAL=for later");
        store(SWORD, coal(63));
        look();
        assertTrue(rows(2).contains("|Enchanted Coal ×63|You tagged it"), rows(2).toString());
    }

    @Test
    void aLockedSlotLocksWhatLiesInIt() {
        held = List.of(coal(64), STAR);
        settings().set(SlotLock.SLOTS, "4");
        game.kernel().events().post(new InventorySnapshot(Map.of(4, coal(64))));
        game.ticks(20);
        look();
        assertEquals(List.of("|Enchanted Coal ×64|In a locked slot"), rows(2));
    }

    @Test
    void marksTheSlotsUntilStopped() {
        store(SWORD, coal(64), ROD);
        look();
        assertEquals("Marked 1 item in your menus. Stop: /sbu clean stop", clean("mark"));
        press(1, 0, "Mark in menus");
        var menu = open("Large Backpack (Slot #3)", SWORD, coal(64), ROD);
        assertEquals(Set.of(9, 10), marked(menu));
        warp(1);
        assertEquals(Set.of(10, 9), marked(open("Large Backpack (Slot #3)", SWORD, coal(64), ROD)), "after a warp too");
        assertEquals("Marks removed", clean("stop"));
        assertEquals(Set.of(), marked(open("Large Backpack (Slot #3)", SWORD, coal(64), ROD)));
        clean("mark");
        now += 16 * 60_000;
        game.ticks(20);
        assertEquals("Nothing is marked", clean("stop"));
        var wrong = game.services().modCommands().run("clean up");
        assertFalse(wrong.done());
    }

    private Set<Integer> marked(Menu menu) {
        var slots = new LinkedHashSet<Integer>();
        for (var item : menu.items()) {
            if (game.services().slotOverlays().menuSlotDecoration(item, menu).flatMap(d -> d.outline().isPresent()
                    ? Optional.of(d) : Optional.empty()).isPresent()) slots.add(item.slot());
        }
        return slots;
    }

    @Test
    void upgradesOfStoredGearAreRememberedAndItsBuyersKnown() {
        var starred = new SkyblockItem("ASPECT_OF_THE_END", Optional.of("s"), "Aspect of the End", List.of(), 1, Optional.empty(), "SWORD", true,
                Optional.of("fabled"), 5, 10, true, new HashMap<>(Map.of("sharpness", 6)), Map.of("COMBAT_0", "FINE"), List.of("COMBAT_0"),
                Optional.empty(), Map.of("dyed_color", 0xAABBCC, "secret", "x"));
        store(starred);
        warp(1);
        look();
        assertEquals(List.of("|Aspect of the End|Upgraded: 5 stars"), rows(1));
        String facts = ItemFacts.of(starred);
        assertFalse(facts.contains("secret"), facts);
        var back = ItemFacts.read(new StoragePage.Slot(0, "minecraft:stick", Optional.of("ASPECT_OF_THE_END"), 1, "Aspect of the End", false,
                Optional.of(new StoragePage.Details("ASPECT_OF_THE_END", Optional.of("p"), facts)), List.of("Aspect of the End"))).orElseThrow();
        assertEquals("SWORD", back.type());
        assertEquals(starred.enchantments(), back.enchantments());
        assertEquals(starred.gems(), back.gems());
        assertEquals(starred.unlockedGemSlots(), back.unlockedGemSlots());
        assertEquals(List.of(5, 10, true, true), List.of(back.stars(), back.hotPotatoBooks(), back.recombobulated(), back.artOfWar()));
        assertEquals(0xAABBCC, back.number("dyed_color").orElseThrow().intValue());
    }

    /** The mod watched for weeks, but not this sword: it came yesterday. */
    @Test
    void whatWasBoughtYesterdayIsNotForSale() {
        store(SWORD);
        use(ROD, 20);
        var bought = KitsTest.stack("ASPECT_OF_THE_END", "Aspect of the End", 1, "new", "SWORD");
        store(SWORD, bought);
        use(ROD, 1);
        look();
        assertEquals(List.of("List on the Auction House|Aspect of the End|Not used in 21 days of playing"), rows(0));
        assertEquals(List.of("|Aspect of the End|No use seen yet"), rows(1));
        use(ROD, 12);
        warp(1);
        look();
        assertEquals(1, rows(0).size(), "13 days");
        use(ROD, 1);
        look();
        assertEquals(2, rows(0).size(), rows(0).toString());
    }

    @Test
    void itsDaysGoWithItThroughUpgradesAndPages() {
        store(SWORD);
        use(ROD, 10);
        game.kernel().events().post(new InventorySnapshot(Map.of(3, SWORD, 8, STAR)));
        use(ROD, 1);
        game.kernel().events().post(new InventorySnapshot(Map.of(8, STAR)));
        var named = KitsTest.stack("ASPECT_OF_THE_END", "Sharp Aspect of the End", 1, "sword", "SWORD");
        open("Ender Chest (1/9)", named);
        game.accept(new Facts.MenuClosed(1));
        use(ROD, 3);
        look();
        assertEquals(List.of("List on the Auction House|Sharp Aspect of the End|Not used in 14 days of playing"), rows(0));
    }

    /** Equal pieces without an id of their own: nobody can say which one is new. */
    @Test
    void aSecondCopyThatCanNotBeToldApartStartsOver() {
        game.prices().lowestBin("OLD_CAP", 5e6).averageBin("OLD_CAP", 5e6, 5e6).cleanBin("OLD_CAP", 5e6, 20);
        var cap = KitsTest.stack("OLD_CAP", "Old Cap", 1, null, "HELMET", "Defense: +5", "RARE HELMET");
        var tracker = game.services().trackers().tracker(Id.of("items.clean_out"));
        store(cap);
        use(ROD, 20);
        String before = tracker.label("items").orElseThrow();
        assertTrue(before.contains("=1,0,21,1"), before);
        warp(1);
        store(cap, cap);
        String after = tracker.label("items").orElseThrow();
        assertTrue(after.contains("=21,0,21,2"), after);
    }

    @Test
    void aSaveWithoutTheseDaysStartsNow() {
        settings().set(CleanOut.MIN_VALUE, 0L);
        var tracker = game.services().trackers().tracker(Id.of("items.clean_out"));
        long today = now / DAY;
        tracker.setLabel("days", "40=" + today);
        tracker.setLabel("used", StorageStock.fingerprint("rod") + "=" + (today - 5));
        warp(1);
        store(SWORD, ROD);
        game.prices().lowestBin("ROD_OF_THE_SEA", 2e6).averageBin("ROD_OF_THE_SEA", 2e6, 2e6).cleanBin("ROD_OF_THE_SEA", 2e6, 20);
        look();
        assertEquals(List.of("|Aspect of the End|No use seen yet"), rows(1));
        assertEquals(List.of("|Rod of the Sea|Last used 5 days of playing ago"), rows(2));
        assertTrue(tracker.label("used").isEmpty());
    }

    /** Switched off, the Museum shows nothing, but what it still misses is known. */
    @Test
    void theMuseumIsAskedWhileItsFeatureIsOff() {
        var entries = List.of(new MuseumEntry("ASPECT_OF_THE_END", "WEAPONS", "NOVICE", 5, Optional.empty(), Optional.empty(), List.of(), false, false));
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream().filter(f ->
                Set.of("items.clean_out", "items.museum").contains(f.id().value())).toList());
        game = ReplayHarness.withServices(folder.resolve("museum"), () -> Instant.ofEpochMilli(now), only);
        game.kernel().services().register(ItemUpgrades.class, new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            @Override public List<MuseumEntry> museumEntries() { return entries; }
        });
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.prices().name("ASPECT_OF_THE_END", "Aspect of the End").lowestBin("ASPECT_OF_THE_END", 40e6)
                .averageBin("ASPECT_OF_THE_END", 40e6, 40e6).cleanBin("ASPECT_OF_THE_END", 40e6, 20);
        settings().set(Setting.toggle("items.museum.enabled", true), false);
        warp(1);
        game.menuInTwoParts(1, "Museum ➜ Weapons", List.of(
                new SlotItem(10, "minecraft:gray_dye", null, 1, GameText.of("Aspect of the End"), List.of())));
        game.accept(new Facts.MenuClosed(1));
        store(SWORD);
        look();
        press(1, 0, "Don't need it");
        warp(1);
        look();
        assertTrue(rows(0).getFirst().startsWith("List on the Auction House|"), rows(0).toString());
        assertTrue(new CleanPageText(page).of(0).contains("Missing there"), new CleanPageText(page).of(0));
    }

    /** What the details of a row say. */
    private record CleanPageText(RankedPage page) {
        String of(int row) { return page.details(page.rows(0).get(row).id()).toString(); }
    }
}
