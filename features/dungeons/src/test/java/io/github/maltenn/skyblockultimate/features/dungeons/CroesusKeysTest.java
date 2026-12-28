package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** +1 on opened runs, and what the player has seen in them since. */
class CroesusKeysTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b11";
    private Instant time = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> time, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        settings.set(io.github.maltenn.skyblockultimate.api.price.BazaarTax.SETTING, 0L);
        game.warp("mini1", "dungeon_hub", "Apple", PROFILE);
        game.services().setInventory(match -> match.test(PuzzleStatusTest.item(DungeonStock.KEY)));
        game.prices().name("APPLE", "Apple").bazaar("APPLE", 1000, 1000).name("GEM", "Gem").bazaar("GEM", 5000, 5000)
                .bazaar("DUNGEON_CHEST_KEY", 300, 300);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private static SlotItem run(int slot, String mate, String ago, String status) {
        return icon(slot, "The Catacombs", "Floor VII", "", "Players:", mate + ": Mage (41)", "",
                "Completed: " + ago, status);
    }

    private static SlotItem taken(int slot, String mate) {
        return run(slot, mate, "4 minutes ago", "Opened Chest: Wood");
    }

    private static SlotItem chest(int slot, String tier, String drop, String cost, String status) {
        return icon(slot, tier, "Contents", drop, "", "Cost", cost, "", status);
    }

    private void page(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    /** Opens a run whose free chest is taken; Gold costs {@code coins} and holds an apple worth 1,000. */
    private void look(int slot, String coins) {
        look(slot, chest(11, "Wood", "Apple", "FREE", "Already opened!"), chest(12, "Gold", "Apple", coins, ""));
    }

    private void look(int slot, SlotItem... chests) {
        game.kernel().events().post(new MenuClick(slot, 0, time.toEpochMilli()));
        page("Catacombs - Floor VII", chests);
    }

    private boolean marked(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .flatMap(d -> d.corner()).equals(Optional.of("+1"));
    }

    @Test
    void theMarkGoesOnceNoChestIsWorthAKey() {
        page("Croesus", taken(10, "Finch"), taken(11, "River"));
        assertTrue(marked(10) && marked(11), "nothing seen yet");
        look(10, "800 Coins"); // 1,000 - 800 - 300 for the key
        page("Croesus", taken(10, "Finch"), taken(11, "River"));
        assertFalse(marked(10));
        assertTrue(marked(11), "never looked into");
        look(11, "600 Coins");
        page("Croesus", run(10, "Finch", "9 minutes ago", "Opened Chest: Wood"), taken(11, "River"));
        assertFalse(marked(10), "the time on the icon moves on");
        page("Croesus", run(10, "Finch", "Oct 18, 2026 09:32", "Opened Chest: Wood"), taken(11, "River"));
        assertFalse(marked(10), "a date instead of an age");
        assertTrue(marked(11), "100 coins of profit");
        settings.set(ChestProfit.KEY_MARGIN, 101L);
        page("Croesus", taken(10, "Finch"), taken(11, "River"));
        assertFalse(marked(11));
        settings.set(ChestProfit.KEY_ADVICE, false);
        page("Croesus", taken(10, "Finch"), taken(11, "River"));
        assertTrue(marked(10) && marked(11), "no advice wanted");
    }

    /** An apple for 1,000 in a chest for 690: 10 coins over the key before the Bazaar tax, 2.50 short of it after. */
    @Test
    void theMarkCountsWhatASaleCosts() {
        page("Croesus", taken(10, "Finch"));
        look(10, "690 Coins");
        page("Croesus", taken(10, "Finch"));
        assertTrue(marked(10));
        settings.set(io.github.maltenn.skyblockultimate.api.price.BazaarTax.SETTING, 125L);
        look(10, "690 Coins");
        page("Croesus", taken(10, "Finch"));
        assertFalse(marked(10));
    }

    @Test
    void theChestTakenLaterNoLongerCounts() {
        page("Croesus", run(10, "Finch", "4 minutes ago", "No chests opened yet!"));
        look(10, chest(11, "Wood", "Apple", "900 Coins", ""), chest(12, "Gold", "Gem", "FREE", ""));
        page("Croesus", taken(10, "Finch"));
        assertTrue(marked(10), "Gold is left");
        page("Croesus", run(10, "Finch", "4 minutes ago", "Opened Chest: Gold"));
        assertFalse(marked(10), "only Wood is left, at a loss");
        page("Croesus", run(10, "Finch", "4 minutes ago", "Opened Chest:"));
        assertTrue(marked(10), "which one is gone is not known");
    }

    @Test
    void whatIsNotKnownKeepsTheMark() {
        page("Croesus", taken(10, "Finch"));
        look(10, chest(11, "Wood", "Apple", "FREE", "Already opened!"), chest(12, "Gold", "Strange Thing", "800 Coins", ""));
        page("Croesus", taken(10, "Finch"));
        assertTrue(marked(10), "a drop without a price");
        look(10, chest(11, "Wood", "Apple", "FREE", "Already opened!"), chest(12, "Gold", "Apple", "800 Coins", ""),
                icon(13, "Diamond"));
        page("Croesus", taken(10, "Finch"));
        assertTrue(marked(10), "a chest that did not load");
        look(10, chest(11, "Wood", "Apple", "FREE", "Already opened!"), chest(12, "Gold", "Apple", "800 Coins", ""),
                chest(13, "Diamond", "Gem", "FREE", ""), chest(14, "Emerald", "Strange Thing", "800 Coins", ""));
        page("Croesus", taken(10, "Finch"));
        assertTrue(marked(10), "one good chest is enough");
        time = time.plusSeconds(60);
        page("Catacombs - Floor VII", chest(11, "Wood", "Apple", "FREE", "Already opened!"),
                chest(12, "Gold", "Apple", "800 Coins", ""));
        page("Croesus", taken(10, "Finch"));
        assertTrue(marked(10), "a list nobody clicked for");
    }

    @Test
    void newRunsPushTheOthersDown() {
        page("Croesus", taken(10, "Finch"), taken(16, "River"));
        look(10, "800 Coins");
        page("Croesus", taken(10, "Finch"), taken(16, "River"));
        look(16, "800 Coins");
        game.accept(new Facts.MenuClosed(1));
        won();
        game.warp("mini2", "dungeon_hub", "Apple", PROFILE);
        page("Croesus", taken(10, "Heron"), taken(11, "Finch"), taken(19, "River"));
        assertTrue(marked(10));
        assertFalse(marked(11));
        assertFalse(marked(19), "the next row");
        won();
        page("Croesus", taken(10, "Heron"), taken(11, "Heron"), taken(12, "Wren"), taken(20, "River"));
        assertTrue(marked(12), "another run stands there");
        assertFalse(marked(20));
        won();
        page("Croesus", taken(20, "River"), taken(21, "River"));
        assertTrue(marked(21), "two runs that look the same after a count");
    }

    private void won() {
        game.kernel().services().get(Triggers.class).fire(DungeonStats.BOSS_DEFEATED, Map.of("floor", "F7"));
    }

    @Test
    void pagesAndProfilesStayApart() {
        page("(2/2) Croesus", taken(10, "Finch"));
        look(10, "800 Coins");
        page("(1/2) Croesus", taken(10, "Finch"));
        assertTrue(marked(10));
        page("(2/2) Croesus", taken(10, "Finch"));
        assertFalse(marked(10));
        game.warp("mini3", "dungeon_hub", "Pear", "691d6a3b-23ea-4541-80b5-771facc73b12");
        page("(2/2) Croesus", taken(10, "Finch"));
        assertTrue(marked(10));
    }
}
