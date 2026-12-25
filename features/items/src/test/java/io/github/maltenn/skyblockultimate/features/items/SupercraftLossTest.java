package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SupercraftLossTest {
    private static final String AMOUNT = "Crafting 100 items into your sacks!";
    private static final String HAVE = "\u2714 64,000/3,200 (2,000x) Ore";
    private ReplayHarness game;
    private long now = 100_000;
    private String result = "BAR";

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().equals(Id.of("items.supercraft_loss"))).toList()));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        // 3,200 ore sell for 3.16M after tax, 100 bars for at most 1.09M.
        game.prices().name("ORE", "Ore").name("BAR", "Bar").bazaar("ORE", 1_100, 1_000).bazaar("BAR", 11_000, 10_000);
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void open(String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Bar Recipe"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:iron_ore", "ORE", 32, GameText.of("Ore"), List.of()),
                new SlotItem(23, "minecraft:crafting_table", null, 1, GameText.of("Crafting Table"), List.of()),
                new SlotItem(25, "minecraft:iron_ingot", result, 1, GameText.of("Bar"), List.of()),
                new SlotItem(32, "minecraft:golden_pickaxe", null, 1, GameText.of("Supercraft"),
                        Arrays.stream(lore).map(GameText::of).toList()))));
    }

    private Optional<String> click(String name, Press press) {
        var icon = new SkyblockItem(ItemGuard.MENU_ICON_ID, Optional.empty(), name, List.of(), 1, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        return game.services().itemGuard().check(icon, Action.MENU, ItemGuard.NO_SLOT, press);
    }

    private boolean stops() {
        now += 10_000;
        return click("Supercraft", Press.LEFT).isPresent();
    }

    private String tip(boolean shift, String... lore) {
        var text = new StringJoiner("|");
        game.services().tooltips().iconLines(List.of(lore), shift).forEach(l -> text.add(l.text()));
        return text.toString();
    }

    @Test void aLosingCraftNeedsASecondClick() {
        var fired = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(SupercraftLoss.STOPPED, fired::add);
        open(HAVE, AMOUNT);
        assertEquals("Loses 2.1M \u00b7 click twice to craft", tip(false, HAVE, AMOUNT));
        assertTrue(tip(true, HAVE, AMOUNT).contains("Result sells for 1.1M at best"), tip(true, HAVE, AMOUNT));
        assertEquals("", tip(false, "Other"));
        assertTrue(click("Close", Press.LEFT).isEmpty());
        assertEquals("selling the materials pays 2.1M coins more", click("Supercraft", Press.LEFT).orElseThrow());
        assertTrue(click("Supercraft", Press.RIGHT).isEmpty());
        // Shift may craft everything, so a stopped small amount does not confirm it.
        assertTrue(click("Supercraft", Press.SHIFT).orElseThrow().contains("41"));
        assertTrue(click("Supercraft", Press.SHIFT).isEmpty());
        assertEquals("Bar", fired.getFirst().get("item"));
        assertEquals(2, fired.size());
        double left = (double) fired.get(0).get("loss"), shift = (double) fired.get(1).get("loss");
        assertTrue(left > 2_000_000 && shift > 10 * left, left + " " + shift);
        game.accept(new Facts.MenuClosed(1));
        assertFalse(stops());
        assertEquals("", tip(false, HAVE, AMOUNT));
    }

    @Test void onlyASecondClickInTimePasses() {
        open(HAVE, AMOUNT);
        assertTrue(click("Supercraft", Press.LEFT).isPresent());
        assertTrue(click("Supercraft", Press.LEFT).isEmpty());
        assertTrue(click("Supercraft", Press.LEFT).isPresent());
        now += 4_000;
        assertTrue(click("Supercraft", Press.LEFT).isPresent());
    }

    @Test void quietWhenItIsFineUnknownImpossibleOrWanted() {
        open(HAVE);
        assertFalse(stops(), "one craft loses too little");
        open("\u2716 32/3,200 Ore", AMOUNT);
        assertFalse(stops(), "not enough materials");
        open(HAVE, AMOUNT, "Recipe not unlocked!");
        assertFalse(stops());
        open(HAVE, AMOUNT);
        assertTrue(stops());
        var settings = game.kernel().settings();
        settings.set(SupercraftLoss.MIN_LOSS, 3_000_000L);
        assertFalse(stops());
        settings.set(SupercraftLoss.MIN_LOSS, 0L);
        settings.set(SupercraftLoss.MIN_PERCENT, 80L);
        assertFalse(stops());
        settings.set(SupercraftLoss.MIN_PERCENT, 20L);
        settings.set(SupercraftLoss.ALLOW, "stone, bar");
        assertFalse(stops());
        settings.set(SupercraftLoss.ALLOW, "");
        settings.set(ShoppingList.ITEMS, "Bar:10");
        assertFalse(stops());
        settings.set(ShoppingList.ITEMS, "");
        assertTrue(stops());
        game.prices().valuation(Valuation.NPC);
        assertFalse(stops());
    }

    @Test void orderDepthAndABetterWayToSellCount() {
        open(HAVE, AMOUNT);
        // Only 500 ore find a buyer at this price.
        orders(500);
        assertFalse(stops());
        orders(9_000);
        assertTrue(stops());
        game.prices().npc("BAR", 30_000);
        assertFalse(stops());
    }

    private void orders(long amount) {
        game.prices().bazaarBook("ORE", new BazaarBook(List.of(new BazaarBook.Level(1_000, amount, 1)), List.of(), 0, 0,
                Instant.EPOCH));
    }

    @Test void aGoalFurtherUpWantsItToo() {
        result = "ENCHANTED_COAL_BLOCK";
        game.prices().bazaar(result, 11_000, 10_000);
        open(HAVE, AMOUNT);
        assertTrue(stops());
        game.kernel().settings().set(SupercraftPresets.TARGETS, "ENCHANTED_LAVA_BUCKET:1");
        assertFalse(stops());
    }
}
