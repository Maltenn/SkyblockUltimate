package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What is said beside a chest that somebody else used since. */
class ChestLookTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final Vec3 CHEST = new Vec3(5, 64, 5);
    private static final long DAY = 86_400_000;
    private static final SlotItem SWORD = item(0, "ASPECT_OF_THE_DRAGON", "Aspect of the Dragons", 1);
    private static final SlotItem COAL = item(1, "ENCHANTED_COAL", "Enchanted Coal", 12);
    /** An item list in which the id tells the rarity. */
    private static final ItemUpgrades LIST = new ItemUpgrades() {
        @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
        @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
        @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
        @Override public Optional<CatalogFacts> facts(String id) {
            Rarity tier = id.startsWith("LEGEND") ? Rarity.LEGENDARY : Rarity.EPIC;
            return Optional.of(new CatalogFacts("SWORD", Optional.of(tier), Optional.empty(), false, Optional.empty()));
        }
    };
    private ReplayHarness game;
    private long now = 100_000;
    private String around = "minecraft:air";
    private boolean minion;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(CHEST); }
        });
        game.kernel().services().register(ItemUpgrades.class, LIST);
        game.prices().lowestBin("ASPECT_OF_THE_DRAGON", 900_000).bazaar("ENCHANTED_COAL", 1_000, 900);
        home("Apple (Co-op)");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void home(String profile) {
        game.warp("mini1", "dynamic", profile, PROFILE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
    }

    private static SlotItem item(int slot, String id, String name, int count) {
        return new SlotItem(slot, "minecraft:stone", id, count, GameText.of(name), List.of());
    }

    private void contents(SlotItem... slots) {
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private void open(SlotItem... slots) {
        game.kernel().events().post(new BlockUsed("minecraft:chest", CHEST, now));
        game.accept(new Facts.MenuOpened(1, GameText.of("Chest"), 27));
        contents(slots);
    }

    /** Long enough to see all of it, with the blocks around it. */
    private String settle() {
        game.ticks(5);
        var ids = new ArrayList<>(Collections.nCopies(27, "minecraft:air"));
        ids.set(4, around); // under the chest
        var seen = new ArrayList<Facts.SeenEntity>();
        seen.add(AreaFact.encode(new BlockArea(CHEST.add(-1, -1, -1), 3, 3, 3, ids)));
        if (minion) seen.add(new Facts.SeenEntity(9, Facts.SeenEntity.HEAD, "texture:abc", 6.5, 64, 5.5, .5, 1, "abc", 100L));
        game.accept(new Facts.Entities("Me", 5, 64, 5, seen));
        game.ticks(10);
        return panel();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(100, 60);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private void look(SlotItem... slots) {
        open(slots);
        settle();
        close();
    }

    @Test
    void whatIsGoneAndWhatIsNew() {
        look(SWORD);
        now += 3 * DAY;
        open(COAL);
        String card = settle();
        assertTrue(card.contains("Since your last look"), card);
        assertTrue(card.contains("3d ago"), card);
        assertTrue(card.contains("Aspect of the Dragons"), card);
        assertTrue(card.contains("\u22121"), card);
        assertTrue(card.contains("+12"), card);
        assertEquals(List.of(), game.alerts(), "beside the chest and nowhere else");
        close();
        assertFalse(panel().contains("last look"));
        open(COAL);
        assertFalse(settle().contains("last look"), "that was the last look");
    }

    @Test
    void ownMovesAreTheLastLook() {
        look(SWORD, COAL);
        open(SWORD, COAL);
        assertFalse(settle().contains("last look"));
        contents(COAL);
        assertFalse(settle().contains("last look"));
        close();
        now += DAY;
        open(COAL);
        assertFalse(settle().contains("last look"));
    }

    @Test
    void anItemTakenAtOnceIsNotSomebodyElse() {
        look(SWORD, COAL);
        open(SWORD, COAL);
        contents(COAL);
        assertFalse(settle().contains("last look"));
    }

    @Test
    void contentsThatComeInTwoParts() {
        look(SWORD, COAL);
        open(COAL);
        contents(SWORD, COAL);
        assertFalse(settle().contains("last look"));
    }

    @Test
    void aChestClosedAtOnceSaysNothingNextTime() {
        open(SWORD);
        close();
        open();
        assertFalse(settle().contains("last look"));
        close();
        look(SWORD);
        open();
        assertTrue(settle().contains("last look"), "seen in full since");
    }

    @Test
    void smallThingsStaySilentUnlessItIsALot() {
        look(COAL);
        open();
        assertFalse(settle().contains("last look"), "11k coins");
        close();
        look(IntStream.range(0, 18).mapToObj(i -> item(i, "COBBLESTONE", "Cobblestone", 64)).toArray(SlotItem[]::new));
        open();
        assertTrue(settle().contains("Cobblestone"), panel());
        close();
        game.kernel().settings().set(IslandChests.CHANGES, false);
        look(SWORD);
        open();
        assertFalse(settle().contains("last look"));
    }

    @Test
    void aPetAndALegendaryItemWithoutAPriceAreNamed() {
        game.prices().npc("LEGEND_BOUND", 10).bazaar("LEGEND_CHEAP", 20, 10);
        for (SlotItem rare : List.of(item(0, "PET", "[Lvl 100] Golden Dragon", 1), item(0, "LEGEND_BOUND", "Bound Sword", 1))) {
            look(rare);
            open();
            String card = settle();
            assertTrue(card.contains(rare.name().plain().substring(0, 8)), card);
            assertTrue(card.contains("\u22121"), card);
            close();
        }
        for (SlotItem dull : List.of(item(0, "EPIC_BOUND", "Dull Sword", 1), item(0, "LEGEND_CHEAP", "Cheap Dust", 1))) {
            look(dull);
            open();
            assertFalse(settle().contains("last look"), dull.toString());
            close();
        }
        open();
        settle();
        close();
        open(item(0, "PET", "[Lvl 1] Rabbit", 1));
        assertFalse(settle().contains("last look"), "nothing is gone");
        close();
        open(item(0, "PET", "[Lvl 2] Rabbit", 1));
        assertFalse(settle().contains("last look"), "the same pet, a level higher");
    }

    @Test
    void hoppersMoveThingsThemselves() {
        look(SWORD);
        around = "minecraft:hopper";
        open();
        assertFalse(settle().contains("last look"));
    }

    @Test
    void aMinionFillsTheChestBesideIt() {
        look(SWORD);
        minion = true;
        open();
        assertFalse(settle().contains("last look"));
    }

    @Test
    void withoutTheBlocksAroundItNothingIsSaid() {
        look(SWORD);
        open();
        game.ticks(200);
        assertFalse(panel().contains("last look"));
        assertTrue(game.session().mobs().areaRequests().stream().allMatch(r -> r.min().equals(CHEST)), "the reading ended");
    }

    @Test
    void onlyInACoop() {
        for (String alone : List.of("Apple", "Apple (Ironman)")) {
            home(alone);
            look(SWORD);
            open();
            assertFalse(settle().contains("last look"), alone);
            close();
        }
    }

    @Test
    void aWarpKeepsTheLastLook() {
        look(SWORD);
        home("Apple (Co-op)");
        now += 3_600_000;
        open();
        assertTrue(settle().contains("1h ago"));
    }
}
