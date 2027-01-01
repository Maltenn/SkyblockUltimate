package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GearUpgradesTest {
    private static final MenuContents INVENTORY = new MenuContents(Optional.empty(), List.of());
    private static final SkyblockItem HELMET = item("TEST_HELMET", ",\"modifier\":\"pure\",\"rarity_upgrades\":1", "Strength: +100", "EPIC HELMET");
    private static final SkyblockItem BOOTS = item("TEST_BOOTS", ",\"modifier\":\"pure\",\"hot_potato_count\":4", "Strength: +100", "LEGENDARY BOOTS");
    private static final SkyblockItem SWORD = item("TEST_SWORD", ",\"modifier\":\"sharp\",\"hot_potato_count\":15", "LEGENDARY SWORD");

    @TempDir Path folder;
    private ReplayHarness game;

    private static SkyblockItem item(String id, String fields, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"" + fields + "}"), id, List.of(lore), 1).orElseThrow();
    }

    private static void prices(FixedPrices prices) {
        prices.bazaar("HOT_POTATO_BOOK", 50_000, 40_000).bazaar("FUMING_POTATO_BOOK", 1.3e6, 1.2e6)
                .bazaar("RECOMBOBULATOR_3000", 9e6, 8e6).bazaar("THE_ART_OF_WAR", 22e6, 21e6);
    }

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        prices(game.prices());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        game.kernel().settings().set(UpgradeAudit.ENCHANTS, false);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void wear() {
        game.kernel().events().post(new WornSnapshot(Map.of(39, HELMET, 36, BOOTS)));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, SWORD)));
    }

    private String drawn() {
        parts();
        return drawn;
    }

    private String drawn = "";

    /** What answers to the pointer, from the top down. */
    private List<PanelPart> parts() {
        var panels = game.services().menuPanels();
        panels.refresh();
        var size = panels.update(INVENTORY, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(200, 250);
        panels.drawList().replay(canvas);
        drawn = canvas.toString();
        var found = new LinkedHashSet<PanelPart>();
        for (float y = 0; y < size.height(); y++) {
            for (float x = 0; x < size.width(); x += 4) panels.partAt(x, y).ifPresent(found::add);
        }
        return List.copyOf(found);
    }

    private void click(int part) {
        parts().get(part).local().orElseThrow().run();
    }

    @Test
    void forgeIngredientsGoOnAndOffTogether() {
        var drill = item("TITANIUM_DRILL_4", "", "LEGENDARY DRILL");
        game.session().values().publish(SkyblockValues.HELD_ITEM).set(drill);
        game.prices().bazaar("TREASURITE", 100, 80).bazaar("STARFALL", 10, 8);
        click(0);
        assertTrue(drawn().contains("Starfall Seasoning"), drawn());
        click(1);
        String list = game.kernel().settings().get(ShoppingList.ITEMS);
        assertEquals(16, ShoppingListBook.amount(list, "TREASURITE", "Treasurite"));
        assertEquals(64, ShoppingListBook.amount(list, "STARFALL", "Starfall"));
        click(1);
        assertEquals("", game.kernel().settings().get(ShoppingList.ITEMS));
        String oneSpace = String.join("; ", java.util.stream.IntStream.range(0, ShoppingListBook.MOST - 1)
                .mapToObj(i -> "Item " + (char) ('A' + i)).toList());
        game.kernel().settings().set(ShoppingList.ITEMS, oneSpace);
        click(1);
        assertEquals(oneSpace, game.kernel().settings().get(ShoppingList.ITEMS), "no partial Forge purchase");
    }

    @Test
    void openedItListsBuysAndTakesBack() {
        wear();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 9,000,000"))));
        click(0);
        String open = drawn();
        assertTrue(open.contains("Boots: 6 Hot Potato Books") && open.contains("300k"), open);
        assertTrue(open.contains("Sword: Recombobulator") && open.contains("With your purse"), open);
        assertTrue(open.contains("+2.8%"), open);
        // Recombobulators for sword and boots are the fifth and sixth row.
        click(5);
        assertEquals("RECOMBOBULATOR_3000", game.kernel().settings().get(ShoppingList.ITEMS));
        click(6);
        assertEquals("RECOMBOBULATOR_3000:2", game.kernel().settings().get(ShoppingList.ITEMS));
        click(5);
        assertEquals("RECOMBOBULATOR_3000:1", game.kernel().settings().get(ShoppingList.ITEMS));
        assertTrue(parts().stream().allMatch(part -> part.click().isEmpty()), "never sends anything");
        game.kernel().settings().set(Setting.toggle("items.shopping_list.enabled", true), false);
        game.kernel().features().refresh();
        // What is left is the button and the page.
        assertEquals(2, parts().stream().filter(part -> part.local().isPresent()).count(), "no list to add to");
        click(0);
        assertFalse(drawn().contains("Hot Potato"));
    }

    /** What was clicked is forgotten with a restart, the buy list is not: the row has to find its part there. */
    @Test
    void aPartListedBeforeARestartIsTakenOffNotAddedAgain() {
        game.kernel().settings().set(ShoppingList.ITEMS, "Coal:5; RECOMBOBULATOR_3000");
        wear();
        click(0);
        click(5);
        assertEquals("Coal:5", game.kernel().settings().get(ShoppingList.ITEMS), "one click takes it off");
        click(5);
        click(6);
        assertEquals("Coal:5; RECOMBOBULATOR_3000:2", game.kernel().settings().get(ShoppingList.ITEMS));
        // Taken off the buy list by hand in between: the rows follow the list, not what they remember.
        game.kernel().settings().set(ShoppingList.ITEMS, "Coal:5");
        click(6);
        assertEquals("Coal:5; RECOMBOBULATOR_3000", game.kernel().settings().get(ShoppingList.ITEMS));
    }

    @Test
    void everyPieceInOneListMostGainPerCoinFirst() {
        var prices = new FixedPrices();
        prices(prices);
        var plan = GearUpgrades.plan(List.of(HELMET, BOOTS, SWORD, item("OLD", "", "COMMON BOOTS")), prices, null, false);
        assertEquals(List.of("Helmet: 10 Hot Potato Books", "Boots: 6 Hot Potato Books", "Helmet: 5 Fuming Potato Books",
                "Boots: 5 Fuming Potato Books", "Sword: Recombobulator", "Boots: Recombobulator", "Sword: The Art of War",
                "Helmet: The Art of Peace", "Boots: The Art of Peace"),
                plan.rows().stream().map(GearUpgrades.Row::label).toList());
        assertTrue(plan.table().isEmpty());
        assertEquals(List.of("Helmet"), GearUpgrades.plan(List.of(HELMET), prices, null, true).table());
    }

    @Test
    void aSmallButtonUntilItIsOpened() {
        assertFalse(drawn().contains("Gear upgrades"), "nothing worn, nothing said");
        wear();
        String closed = drawn();
        assertTrue(closed.contains("Gear upgrades"), closed);
        assertFalse(closed.contains("Recombobulator"), closed);
        game.kernel().settings().set(UpgradeAudit.PANEL, false);
        assertFalse(drawn().contains("Gear upgrades"));
        game.kernel().settings().set(UpgradeAudit.PANEL, true);
        assertTrue(drawn().contains("Gear upgrades"));
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        wear();
        assertTrue(drawn().contains("Gear upgrades"), "the game sends the armor again after a warp");
    }

    /** The storage search reads the equipment too. */
    private void equipmentOff() {
        for (String id : List.of("items.equipment", "items.storage")) {
            game.kernel().settings().set(Setting.toggle(id + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        game.ticks(2);
    }

    /** Opens the Equipment menu and draws beside it, with the stacks the game shows there. */
    private void visit(Menu menu, SkyblockItem... stacks) {
        game.accept(new Facts.MenuOpened(1, GameText.of(menu.title()), 54));
        game.accept(new Facts.MenuContents(1, menu.items().stream().map(i -> new SlotItem(i.slot(), i.itemId(),
                i.skyblockId().orElse(null), 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList())).toList()));
        game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of(stacks)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        game.accept(new Facts.MenuClosed(1));
    }

    /** A visit to the Equipment menu is asked for only while it would add something, also with Equipment off. */
    @Test
    void theEquipmentIsReadWithItsPanelOff() {
        equipmentOff();
        wear();
        click(0);
        assertTrue(drawn().contains("Open /equipment"), "no slot was read yet: " + drawn());
        visit(WornReaderTest.stats(), item("MOLTEN_NECKLACE", ",\"rarity_upgrades\":1", "EPIC NECKLACE"),
                item("DAVIDS_CLOAK", ",\"rarity_upgrades\":1", "MYTHIC CLOAK"),
                item("IMPLOSION_BELT", "", "Strength: +100", "EPIC BELT"), item("MANTICORE_CLAW", ",\"rarity_upgrades\":1", "LEGENDARY GLOVES"));
        String open = drawn();
        assertFalse(open.contains("Open /equipment"), "all four are read: " + open);
        assertTrue(open.contains("Belt: Recombobulator"), open);
        assertFalse(open.contains("Cloak: Recombobulator"), "it has one: " + open);
    }

    @Test
    void theEquipmentHintGoesWithNothingWorn() {
        equipmentOff();
        wear();
        click(0);
        assertTrue(drawn().contains("Open /equipment"), drawn());
        var worn = java.util.Set.of(10, 19, 28, 37);
        visit(WornReaderTest.with(WornReaderTest.stats().items().stream().filter(i -> !worn.contains(i.slot())).toList()));
        assertFalse(drawn().contains("Open /equipment"), "read, and nothing worn: " + drawn());
    }

    /** The stack of the Equipment menu is gone when the inventory opens: its upgrades are kept in one line. */
    @Test
    void equipmentKeepsItsUpgrades() {
        var cloak = item("TEST_CLOAK", ",\"rarity_upgrades\":1,\"upgrade_level\":4,\"enchantments\":{\"ultimate_wisdom\":3,"
                + "\"growth\":5},\"gems\":{\"JADE_0\":\"FINE\",\"unlocked_slots\":[\"JADE_0\",\"AMBER_0\"]}",
                "Strength: +10", "This item can be reforged!", "a LEGENDARY CLOAK a");
        var slot = WornSlot.worn("TEST_CLOAK", "Cloak", "CLOAK").withFacts(WornFacts.of(cloak));
        var book = new WornBook();
        book.apply("main", new WornReading("menu", Map.of(WornKind.CLOAK, slot)), 5);
        var stored = WornBook.load(book.save());
        assertEquals(book.save(), stored.save());
        var gear = WornFacts.Gear.of(stored, "main");
        assertEquals(3, gear.unread());
        var read = gear.pieces().getFirst();
        assertEquals(cloak.enchantments(), read.enchantments());
        assertEquals(cloak.gems(), read.gems());
        assertEquals(cloak.unlockedGemSlots(), read.unlockedGemSlots());
        assertEquals(cloak.rarity(), read.rarity());
        assertEquals(cloak.stars(), read.stars());
        var prices = new FixedPrices();
        prices(prices);
        assertEquals("damage", UpgradeWorth.job(read, "CLOAK"), "its stats say what it is for");
        assertEquals(MissingUpgrades.of(cloak, "CLOAK", prices, null), MissingUpgrades.of(read, "CLOAK", prices, null));
        // The same piece seen again without its stack keeps them, a save from before them still loads.
        stored.apply("main", new WornReading("menu", Map.of(WornKind.CLOAK, WornSlot.worn("TEST_CLOAK", "Cloak", "CLOAK"))), 9);
        assertEquals(1, WornFacts.Gear.of(stored, "main").pieces().size());
        var old = WornBook.load("v1;main,CLOAK,WORN,TEST_CLOAK,Cloak,CLOAK,5,,100");
        assertEquals("Cloak", old.slot("main", WornKind.CLOAK).name());
        assertEquals(4, WornFacts.Gear.of(old, "main").unread());
        var damaged = WornSlot.worn("X", "X", "CLOAK").withFacts("EPIC|CLOAK|1||x|0|||");
        assertTrue(WornFacts.read(damaged).isEmpty());
    }

    @Test
    void theBuyListAddsUpAndGivesBack() {
        String two = ShoppingListBook.adjust("Coal:5", "RECOMBOBULATOR_3000", "Recombobulator 3000", 1).orElseThrow();
        two = ShoppingListBook.adjust(two, "RECOMBOBULATOR_3000", "Recombobulator 3000", 1).orElseThrow();
        assertEquals("Coal:5; RECOMBOBULATOR_3000:2", two);
        two = ShoppingListBook.adjust(two, "RECOMBOBULATOR_3000", "Recombobulator 3000", -1).orElseThrow();
        assertTrue(ShoppingListBook.lists(two, "RECOMBOBULATOR_3000", ""));
        two = ShoppingListBook.adjust(two, "RECOMBOBULATOR_3000", "Recombobulator 3000", -1).orElseThrow();
        assertEquals("Coal:5", two);
        assertEquals("Coal:5", ShoppingListBook.adjust(two, "RECOMBOBULATOR_3000", "Recombobulator 3000", -1).orElseThrow());
        String full = String.join("; ", java.util.stream.IntStream.range(0, ShoppingListBook.MOST).mapToObj(i -> "Item " + (char) ('A' + i)).toList());
        assertTrue(ShoppingListBook.adjust(full, "COAL", "Coal", 1).isEmpty());
    }

    @Test
    void ironmanSeesNoCoins() {
        game.prices().valuation(Valuation.NPC);
        wear();
        click(0);
        String open = drawn();
        assertTrue(open.contains("Recombobulator"), open);
        assertFalse(open.contains("9M") || open.contains("50k") || open.contains("purse") || open.contains("No price"), open);
        game.kernel().settings().set(Setting.toggle("items.upgrade_audit.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(drawn().contains("Recombobulator"));
    }
}
