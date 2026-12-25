package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.SackKey.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SackKeyTest {
    private ReplayHarness game;
    private long now = 100_000;
    private ValuePublisher<SackStock> sacks;
    private Map<Integer, SkyblockItem> bag = Map.of();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> f.id().equals(SackKey.ID)).toList()));
        game.prices().name("COAL", "Coal").name("ENDER_PEARL", "Ender Pearl");
        game.services().setInventory(match -> bag.values().stream().anyMatch(match));
        island("hub");
        sacks = game.session().values().publish(SackStock.STOCK);
        stored(1000);
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void island(String mode) { game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null)); }

    private void stored(long coal) {
        sacks.set(new SackStock(List.of(new SackStock.Entry("Coal", Optional.of("COAL"), coal, true, 0),
                new SackStock.Entry("Ender Pearl", Optional.empty(), 900, true, 0))));
    }

    private static SkyblockItem item(String id, String name, int count) {
        return ItemReader.read(Map.of("id", id), name, List.of(), count).orElseThrow();
    }

    /** Only the inventory itself: the game posts no snapshot while a menu is open. */
    private void carry(Map<Integer, SkyblockItem> slots) { bag = slots; }

    private Take press(SkyblockItem item, boolean fill) {
        return game.session().values().get(SackKey.PRESS).orElseThrow().take(
                new ItemKeyPressed("sack", Optional.of(item), item.name(), item.lore(), Optional.empty()), fill);
    }

    private Take coal(boolean fill) { return press(item("COAL", "Coal", 1), fill); }

    private void send(Take take) { game.session().values().get(SackKey.PRESS).orElseThrow().sent(take); }

    @Test void oneStackOrWhatFits() {
        carry(Map.of(0, item("COAL", "Coal", 60)));
        assertEquals("gfs COAL 64", coal(false).text());
        assertEquals("gfs COAL 1000", coal(true).text());
        stored(9000);
        // The star in its slot takes no more room than its empty slot did.
        carry(Map.of(0, item("COAL", "Coal", 60), 8, item("SKYBLOCK_MENU", "SkyBlock Menu", 1)));
        // 34 free slots besides the menu's own, and four more on the part stack.
        assertEquals("gfs COAL 2180", coal(true).text());
        assertEquals("gfs ENDER_PEARL 544", press(item("ENDER_PEARL", "Ender Pearl", 1), true).text());
        stored(10);
        assertEquals("gfs COAL 10", coal(false).text());
        stored(0);
        assertEquals("None left in your sacks", coal(false).text());
        var full = new HashMap<Integer, SkyblockItem>();
        for (int i = 0; i < 36; i++) full.put(i, item("STONE", "Stone", 64));
        carry(full);
        stored(100);
        assertEquals("Inventory full", coal(false).text());
    }

    @Test void theLastRequestCountsUntilItArrives() {
        stored(100);
        send(coal(false));
        assertEquals("Wait a moment", coal(false).text());
        now += 1_700;
        assertEquals("gfs COAL 36", coal(false).text());
        stored(36);
        carry(Map.of(0, item("COAL", "Coal", 64)));
        assertEquals("gfs COAL 36", coal(false).text());
        send(coal(false));
        now += 6_000;
        assertEquals("gfs COAL 36", coal(false).text());
    }

    @Test void onlyWhatASackCanHold() {
        assertEquals(Kind.NONE, press(item("ENCHANTED_BOOK", "Enchanted Book", 1), false).kind());
        assertEquals("Not in a sack you have opened yet", press(item("STONE", "Stone", 1), false).text());
        var sword = ItemReader.read(Map.of("id", "HYPERION", "uuid", "a-b"), "Hyperion", List.of(), 1).orElseThrow();
        assertEquals(Kind.NONE, press(sword, false).kind());
        var key = game.session().values().get(SackKey.PRESS).orElseThrow();
        assertEquals("gfs COAL 64", key.take(new ItemKeyPressed("sack", Optional.empty(), "Coal", List.of(),
                Optional.empty()), false).text());
        assertEquals(Kind.NONE, key.take(new ItemKeyPressed("sack", Optional.empty(), "Close", List.of(),
                Optional.empty()), false).kind());
        island("rift");
        assertEquals(Kind.MESSAGE, press(item("COAL", "Coal", 1), false).kind());
    }

    private void recipe() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Enchanted Coal Recipe"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:coal", "COAL", 32, GameText.of("Coal"), List.of()),
                new SlotItem(11, "minecraft:coal", "COAL", 32, GameText.of("Coal"), List.of()),
                new SlotItem(23, "minecraft:crafting_table", null, 1, GameText.of("Crafting Table"), List.of()),
                new SlotItem(25, "minecraft:coal", "ENCHANTED_COAL", 1, GameText.of("Enchanted Coal"), List.of()),
                new SlotItem(32, "minecraft:golden_pickaxe", null, 1, GameText.of("Supercraft"), List.of()))));
    }

    private List<TooltipLine> tip(boolean shift) {
        return game.services().tooltips().lines(item("COAL", "Coal", 1), shift);
    }

    @Test void aRecipeAsksForItsShortfallAndTheTooltipSaysSo() {
        carry(Map.of(0, item("COAL", "Coal", 14)));
        assertTrue(tip(false).isEmpty());
        assertEquals("Sack key takes 64 \u00b7 with Shift 1,000", tip(true).getFirst().text());
        recipe();
        assertEquals("gfs COAL 50", coal(false).text());
        assertEquals("Sack key takes 50", tip(false).getFirst().text());
        carry(Map.of(0, item("COAL", "Coal", 64)));
        assertEquals("gfs COAL 64", coal(false).text());
        assertTrue(tip(false).isEmpty());
        game.kernel().settings().set(SackKey.HINT, false);
        assertTrue(tip(true).isEmpty());
    }

    @Test void whatArrivesInAnOpenMenuCountsAtOnce() {
        recipe();
        send(coal(false));
        now += 2_000;
        carry(Map.of(0, item("COAL", "Coal", 64)));
        assertTrue(tip(false).isEmpty(), "the craft has its coal");
        var full = new HashMap<Integer, SkyblockItem>();
        for (int i = 0; i < 36; i++) full.put(i, item("COAL", "Coal", 64));
        carry(full);
        assertEquals("Inventory full", coal(true).text());
    }

    @Test void theFollowedRecipeCountsWithoutBeingKeptAlive() {
        var recipe = new Recipe("TORCH", RecipeKind.CRAFTING, List.of(new RecipeStack("COAL", 5, 0), new RecipeStack("COAL", 5, 1)),
                List.of(new RecipeStack("TORCH", 1, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty());
        CraftChoices.SESSION.of(game.session().values()).select(recipe, now);
        assertEquals("gfs COAL 10", coal(false).text());
        now += 200_000;
        assertEquals("gfs COAL 10", coal(false).text());
        now += 200_000;
        assertEquals("gfs COAL 64", coal(false).text());
    }

    @Test void aWarpKeepsItWorking() {
        send(coal(false));
        game.warp("mini2", "mining_1", "Apple", "00000000-0000-0000-0000-000000000001");
        now += 2_000;
        assertEquals(Kind.COMMAND, coal(false).kind());
    }
}
