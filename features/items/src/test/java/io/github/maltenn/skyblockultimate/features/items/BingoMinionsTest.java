package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressPatterns;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class BingoMinionsTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(dir, () -> Instant.EPOCH, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> Set.of("items.bingo_minions", "items.minion_helper")
                        .contains(f.id().value())).toList()));
        arrive("Ⓑ Bingo");
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private void arrive(String mode) {
        game.warp("mini1", "hub", "Apple", PROFILE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(mode))));
    }

    private void hold(Object... items) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (int i = 0; i < items.length; i += 2) {
            slots.put(i, ItemReader.read(Map.of("id", items[i]), (String) items[i], List.of(), (Integer) items[i + 1]).orElseThrow());
        }
        game.kernel().events().post(new InventorySnapshot(slots));
        game.ticks(41);
    }

    private String next() {
        return game.session().values().get(BingoMinions.NEXT).orElse("");
    }

    @Test void collectionsRefreshWithoutAnotherInventoryOrTheRecipeBook() {
        hold("COBBLESTONE", 64, "COBBLESTONE", 16, "WOOD_PICKAXE", 1);
        assertEquals("Cobblestone Minion I (Cobblestone I)", next());
        CraftUnlockTest.mining(game);
        game.ticks(41);
        assertEquals("", next());
        CraftUnlockTest.mining(game, "Cobblestone I");
        game.ticks(41);
        assertEquals("Cobblestone Minion I", next());
        arrive("Ⓑ Bingo");
        hold("COBBLESTONE", 64, "COBBLESTONE", 16, "WOOD_PICKAXE", 1);
        assertEquals("Cobblestone Minion I", next());
        game.warp("mini2", "hub", "Pear", CraftUnlockTest.OTHER);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Ⓑ Bingo"))));
        hold("COBBLESTONE", 64, "COBBLESTONE", 16, "WOOD_PICKAXE", 1);
        assertEquals("Cobblestone Minion I (Cobblestone I)", next());
        CraftUnlockTest.mining(game, "Cobblestone");
        game.ticks(41);
        assertEquals("", next());
        hold("COBBLESTONE_GENERATOR_1", 1, "COBBLESTONE", 64, "COBBLESTONE", 64, "COBBLESTONE", 32);
        assertEquals("Cobblestone Minion II", next());
    }

    @Test void higherCraftedTierIsNeverNewAndAnOpenPageBeatsMissing() {
        CraftUnlockTest.mining(game);
        CraftUnlockTest.page(game, "COBBLESTONE_GENERATOR_1", false);
        hold("COBBLESTONE", 64, "COBBLESTONE", 16, "WOOD_PICKAXE", 1);
        assertEquals("Cobblestone Minion I", next());
        game.accept(new Facts.MenuOpened(3, GameText.of("(1/3) Crafted Minions"), 54));
        game.accept(new Facts.MenuContents(3, List.of(new SlotItem(10, "minecraft:stone", null, 1,
                GameText.of("Cobblestone Minion"), List.of(GameText.of("✖ Tier I"), GameText.of("✔ Tier III"))))));
        game.ticks(41);
        assertEquals("", next());
    }

    @Test void onlyAProvenFirstSlayerTierBeatsTheFallback() {
        hold("WOLF_TOOTH", 64, "WOLF_TOOTH", 16, "ENCHANTED_LEATHER", 1);
        assertEquals("", next());
        CraftUnlockTest.wolf(game, 3);
        game.ticks(41);
        assertEquals("", next());
        CraftUnlockTest.wolf(game, 4);
        game.ticks(41);
        assertEquals("Sven Minion I", next());
        game.accept(new Facts.Chat(GameText.of("Zombie Slayer LVL 9 - LVL MAXED OUT!"), false));
        hold("REVENANT_FLESH", 64, "REVENANT_FLESH", 16, "CRYSTALLIZED_HEART", 1);
        assertEquals("", next());
    }

    @Test void theFirstTierFromMaterialsAndTheNextOfACarriedOne() {
        hold("COBBLESTONE", 64);
        assertEquals("", next());
        hold("COBBLESTONE", 64, "COBBLESTONE", 16, "WOOD_PICKAXE", 1);
        assertEquals("Cobblestone Minion I (Cobblestone I)", next());
        hold("COBBLESTONE_GENERATOR_1", 1);
        assertEquals("", next());
        hold("COBBLESTONE_GENERATOR_1", 1, "COBBLESTONE", 64, "COBBLESTONE", 64, "COBBLESTONE", 64);
        assertEquals("Cobblestone Minion II", next());
        // Placed on the island: the first tier is not new any more, also after a warp.
        arrive("Ⓑ Bingo");
        hold("COBBLESTONE", 64, "COBBLESTONE", 64, "WOOD_PICKAXE", 1);
        assertEquals("", next());
    }

    @Test void theInventoryReadBeforeTheProfileIdCounts() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Ⓑ Bingo"))));
        hold("COBBLESTONE", 64, "COBBLESTONE", 16, "WOOD_PICKAXE", 1);
        assertEquals("", next());
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        game.ticks(41);
        assertEquals("Cobblestone Minion I (Cobblestone I)", next());
    }

    @Test void sacksAndTheCraftedMenuCount() {
        game.session().values().publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Cobblestone", Optional.of("COBBLESTONE"), 500, true, 0))));
        hold("WOOD_PICKAXE", 1);
        assertEquals("Cobblestone Minion I (Cobblestone I)", next());
        game.kernel().settings().set(BingoMinions.SACKS, false);
        game.ticks(41);
        assertEquals("", next());
        game.kernel().settings().set(BingoMinions.SACKS, true);
        game.accept(new Facts.MenuOpened(1, GameText.of("(1/3) Crafted Minions"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:stone", null, 1,
                GameText.of("Cobblestone Minion"), List.of(GameText.of("✔ Tier I"), GameText.of("✖ Tier II"))))));
        game.ticks(41);
        assertEquals("", next());
    }

    @Test void everyPageOfTheCraftedMenuCounts() {
        crafted(1, "Wheat Minion");
        hold("COBBLESTONE", 64, "COBBLESTONE", 16, "WOOD_PICKAXE", 1);
        assertEquals("Cobblestone Minion I (Cobblestone I)", next());
        // Each page's head has the same total, so the number of unique crafts does not change.
        crafted(2, "Cobblestone Minion");
        game.ticks(41);
        assertEquals("", next());
    }

    private void crafted(int page, String minion) {
        game.accept(new Facts.MenuOpened(page, GameText.of("(" + page + "/3) Crafted Minions"), 54));
        game.accept(new Facts.MenuContents(page, List.of(
                new SlotItem(4, "minecraft:stone", null, 1, GameText.of("Crafted Minions"),
                        List.of(GameText.of(ProgressPatterns.CRAFTED.examples().getFirst()))),
                new SlotItem(10, "minecraft:stone", null, 1, GameText.of(minion),
                        List.of(GameText.of("✔ Tier I"), GameText.of("✖ Tier II"))))));
    }

    @Test void nothingThatCannotBeCrafted() {
        // The Fishing Minion left in 0.28, the Sven Minion needs Wolf Slayer 4.
        hold("RAW_FISH", 64, "RAW_FISH", 64, "FISHING_ROD", 1);
        assertFalse(next().contains("Fishing"), next());
        hold("WOLF_TOOTH", 64, "WOLF_TOOTH", 64, "WOLF_TOOTH", 64, "WOLF_TOOTH", 64, "ENCHANTED_BONE", 64, "ENCHANTED_BONE", 64,
                "WOOD_SWORD", 1);
        assertFalse(next().contains("Sven"), next());
    }

    @Test void onlyOnBingoAndNoSlayerMinions() {
        hold("REVENANT_FLESH", 64, "REVENANT_FLESH", 64, "REVENANT_FLESH", 64, "ENCHANTED_ROTTEN_FLESH", 64, "WOOD_SWORD", 1);
        assertFalse(next().contains("Revenant"), next());
        arrive("♲ Ironman");
        hold("COBBLESTONE", 64, "COBBLESTONE", 64, "WOOD_PICKAXE", 1);
        assertEquals("", next());
    }
}
