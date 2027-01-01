package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What {@code /sbu find} says about valuable items that are no longer where they were. */
class LostItemsTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private static final Vec3 CHEST = new Vec3(12, 70, -3);
    private static final SkyblockItem STAR = item("SKYBLOCK_MENU", "SkyBlock Menu", null);
    private static final SkyblockItem SWORD = item("HYPERION", "Heroic Hyperion", "u-sword");
    private static final SkyblockItem BOW = item("TERMINATOR", "Terminator", "u-bow");
    private static final SkyblockItem STICK = item("STICK", "Stick", "u-stick");

    private ReplayHarness game;
    private long now = 1_800_000_000_000L;
    private int server, menu;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream().filter(f ->
                Set.of("items.lost_items", "items.storage_preview", "items.island_chests").contains(f.id().value())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.prices().lowestBin("HYPERION", 900_000_000).lowestBin("TERMINATOR", 400_000_000).lowestBin("STICK", 10)
                .bazaar("RECOMBOBULATOR_3000", 6_000_000, 5_900_000).name("RECOMBOBULATOR_3000", "Recombobulator 3000");
        warp("dynamic", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private static SkyblockItem item(String id, String name, String uuid) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void warp(String mode, String profile) {
        game.warp("mini" + ++server, mode, "Apple", profile);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        game.ticks(1);
    }

    private void wait(int seconds) {
        for (int i = 0; i < seconds; i++) {
            now += 1_000;
            game.ticks(20);
        }
    }

    private void slots(SkyblockItem... items) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (var item : items) slots.put(slots.size(), item);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    /** What the player holds from now on, and time enough to believe it. */
    private void hold(SkyblockItem... items) {
        var all = new ArrayList<>(List.of(items));
        all.add(STAR);
        slots(all.toArray(SkyblockItem[]::new));
        wait(5);
    }

    private void open(String title, int size) {
        game.accept(new Facts.MenuOpened(++menu, GameText.of(title), size));
    }

    private void show(int first, SkyblockItem... items) {
        var icons = new ArrayList<SlotItem>();
        for (var item : items) icons.add(new SlotItem(first + icons.size(), "minecraft:stick", item.id(), 1, GameText.of(item.name()), List.of()));
        game.accept(new Facts.MenuContents(menu, icons));
        game.services().menuPanels().update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of(items)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
    }

    private void close() { game.accept(new Facts.MenuClosed(menu)); }

    private void look(String title, SkyblockItem... items) {
        open(title, 54);
        show(9, items);
        wait(2);
        close();
    }

    private void chest(SkyblockItem... items) {
        game.kernel().events().post(new BlockUsed("minecraft:chest", CHEST, now, Optional.empty()));
        open("Chest", 27);
        show(0, items);
        wait(2);
        close();
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    /** The group below the answer, one line an item. */
    private List<String> gone(String words) {
        String text = game.services().modCommands().run("find " + words).text();
        int at = text.indexOf("No longer there:");
        return at < 0 ? List.of() : text.substring(at).lines().skip(1).toList();
    }

    @Test void missingOnlyAfterItsPageWasSeenAgainWithoutIt() {
        hold(SWORD);
        look("Jumbo Backpack (Slot #3)", SWORD);
        hold();
        assertEquals(List.of(), gone("hyperion"));
        wait(3 * 3600);
        look("Ender Chest (1/9)", BOW);
        hold();
        assertEquals(List.of(), gone("hyperion"), "another page says nothing");
        open("Jumbo Backpack (Slot #3)", 54);
        show(9);
        close();
        hold();
        assertEquals(List.of(), gone("hyperion"), "closed too fast to have seen it all");
        open("Jumbo Backpack (Slot #3)", 54);
        wait(3);
        close();
        hold();
        assertEquals(List.of(), gone("hyperion"), "the contents never came");
        look("Jumbo Backpack (Slot #3)", STICK);
        assertEquals(List.of(), gone("hyperion"), "it may be in the inventory");
        hold();
        assertEquals(List.of("Heroic Hyperion · last seen 3h ago in Backpack 3"), gone("hyperion"));
        assertEquals(List.of(), gone("terminator"));
        assertEquals(List.of(), gone("stick"));
        look("Large Backpack (Slot #5)", item("HYPERION", "Withered Hyperion", "u-sword"));
        hold();
        assertEquals(List.of(), gone("hyperion"), "found again under another name");
    }

    @Test void takenAlongReforgedAndPutElsewhereIsNeverMissing() {
        look("Jumbo Backpack (Slot #3)", SWORD);
        hold();
        open("Jumbo Backpack (Slot #3)", 54);
        show(9, SWORD);
        wait(2);
        show(9);
        close();
        hold(item("HYPERION", "Withered Hyperion", "u-sword"));
        assertEquals(List.of(), gone("hyperion"));
        look("Ender Chest (2/9)", item("HYPERION", "Withered Hyperion", "u-sword"));
        look("Jumbo Backpack (Slot #3)");
        hold();
        assertEquals(List.of(), gone("hyperion"));
        hold(item("HYPERION", "Withered Hyperion", "u-sword"));
        open("Loadouts", 54);
        close();
        hold();
        assertEquals(List.of(), gone("hyperion"), "it went into a set nobody saw");
    }

    @Test void aWarpRightAfterAMenuThatKeepsItemsChangesNothing() {
        for (String title : List.of("Loadouts", "Jumbo Backpack (Slot #3)")) {
            hold(SWORD);
            open(title, 54);
            close();
            slots(STAR);
            game.ticks(2);
            warp("hub", ONE);
            hold();
            assertEquals(List.of(), gone("hyperion"), title);
        }
        // Another profile has menus of its own.
        hold(SWORD);
        open("Loadouts", 54);
        close();
        slots(STAR);
        warp("hub", TWO);
        hold(BOW);
        hold();
        assertEquals(List.of("Terminator · last seen just now with you"), gone("terminator"));
    }

    @Test void aMenuBeforeTheProfileIsKnownCountsToo() {
        hold(SWORD);
        game.warp("mini" + ++server, "hub", "Apple", null);
        slots(SWORD, STAR);
        open("Jumbo Backpack (Slot #3)", 54);
        show(9, SWORD);
        close();
        slots(STAR);
        chat("Profile ID: " + ONE);
        hold();
        assertEquals(List.of(), gone("hyperion"));
    }

    @Test void ofTwoMenusNobodyKnowsWhichOneTookIt() {
        for (String other : List.of("Loadouts", "Ender Chest (1/9)")) {
            hold(SWORD);
            for (String title : List.of(other, "Jumbo Backpack (Slot #3)")) {
                open(title, 54);
                close();
            }
            hold();
            look("Jumbo Backpack (Slot #3)", BOW);
            hold();
            assertEquals(List.of(), gone("hyperion"), "it may be in " + other);
        }
    }

    @Test void aSaleBeforeTheProfileIsKnownIsNotLost() {
        hold(SWORD);
        open("Create BIN Auction", 54);
        show(13, SWORD);
        close();
        hold();
        game.warp("mini" + ++server, "hub", "Apple", null);
        chat("[Auction] [VIP+] Alex bought Heroic Hyperion for 850,000,000 coins CLICK");
        chat("Profile ID: " + ONE);
        hold();
        assertEquals(List.of("Heroic Hyperion · sold in the Auction House for 850M, just now"), gone("heroic"));
    }

    @Test void theOldInventoryAfterAMenuProvesNothing() {
        hold(SWORD);
        look("Jumbo Backpack (Slot #3)", SWORD);
        game.kernel().events().post(new WornSnapshot(Map.of()));
        wait(10);
        hold();
        assertEquals(List.of(), gone("hyperion"));
    }

    @Test void anotherInventoryIsNoLoss() {
        hold(SWORD, BOW);
        slots(item("HAUNT", "Haunt", null));
        wait(20);
        hold(SWORD, BOW);
        warp("rift", ONE);
        hold();
        warp("hub", ONE);
        assertEquals(List.of(), gone("hyperion"));
        hold(SWORD);
        assertEquals(List.of("Terminator · last seen just now with you"), gone("terminator"));
    }

    @Test void theShopSaysWhyAndHowLongItCanBeBoughtBack() {
        hold(SWORD, BOW);
        open("Weaponsmith", 54);
        chat("You sold Heroic Hyperion x1 for 400 Coins!");
        game.ticks(2);
        assertTrue(game.newsInChat().stream().anyMatch(line ->
                line.contains("Buy it back in any NPC shop within 1h · Heroic Hyperion, worth 900M")), game.newsInChat().toString());
        close();
        hold(BOW);
        assertEquals(List.of("Heroic Hyperion · sold to an NPC for 400, just now · buy it back within 59m"), gone("hyperion"));
        warp("hub", ONE);
        hold(BOW);
        wait(600);
        assertEquals(List.of("Heroic Hyperion · sold to an NPC for 400, 10m ago · buy it back within 49m"), gone("hyperion"));
        for (int i = 0; i < 10; i++) {
            now += 10;
            chat("You sold Rotten Flesh x64 for 128 Coins!");
        }
        assertEquals(List.of("Heroic Hyperion · sold to an NPC for 400, 10m ago"), gone("hyperion"), "ten others are in the way");
        chat("You bought back Heroic Hyperion x1 for 400 Coins!");
        hold(SWORD, BOW);
        assertEquals(List.of(), gone("hyperion"));
    }

    @Test void oneLineForADearSaleAndNoneForACheapOne() {
        hold(STICK);
        chat("You sold Stick x1 for 1 Coins!");
        chat("You sold Recombobulator 3000 x64 for 64 Coins!");
        chat("You sold Recombobulator 3000 x64 for 64 Coins!");
        game.ticks(2);
        assertEquals(1, game.newsInChat().stream().filter(line -> line.contains("Buy it back")).count());
        game.kernel().settings().set(LostItems.BUY_BACK, false);
        now += 3_600_000;
        chat("You sold Recombobulator 3000 x64 for 64 Coins!");
        game.ticks(2);
        assertEquals(1, game.newsInChat().stream().filter(line -> line.contains("Buy it back")).count());
    }

    @Test void twoOfTheSameNameAndOneSaleNameNeither() {
        hold(SWORD, item("HYPERION", "Heroic Hyperion", "u-second"));
        chat("You sold Heroic Hyperion x1 for 400 Coins!");
        hold();
        assertEquals(2, gone("hyperion").size());
        assertTrue(gone("hyperion").stream().allMatch(line -> line.contains("last seen") && line.endsWith("with you")), gone("hyperion").toString());
    }

    @Test void aTradeIsToldWithoutTheOtherPlayersName() {
        hold(SWORD, BOW);
        open("You                  Player_2", 45);
        show(0, SWORD);
        close();
        chat("Trade completed with [VIP+] Player_2!");
        hold(BOW);
        assertEquals(List.of("Heroic Hyperion · traded just now"), gone("hyperion"));
        assertFalse(saved().contains("Player_2"), saved());
        open("You                  Player_2", 45);
        show(0, BOW);
        close();
        chat("Player_2 cancelled the trade!");
        hold(BOW);
        assertEquals(List.of(), gone("terminator"));
    }

    @Test void auctionsDonationsAndSalvage() {
        var third = item("HYPERION", "Hyperion", "u-third");
        hold(SWORD, BOW, third);
        open("Create BIN Auction", 54);
        show(13, SWORD);
        close();
        hold(BOW, third);
        assertEquals(List.of("Heroic Hyperion · in the Auction House, seen just now"), gone("heroic"));
        chat("[Auction] [VIP+] Alex bought Heroic Hyperion for 850,000,000 coins CLICK");
        assertEquals(List.of("Heroic Hyperion · sold in the Auction House for 850M, just now"), gone("heroic"));
        assertFalse(saved().contains("Alex"), saved());
        open("Confirm Donation", 54);
        show(13, BOW);
        close();
        hold(BOW, third);
        assertEquals(List.of(), gone("terminator"), "the donation was called off");
        open("Confirm Donation", 54);
        show(13, BOW);
        close();
        hold(third);
        assertEquals(List.of("Terminator · donated to the Museum just now"), gone("terminator"));
        open("Salvage Items", 54);
        show(22, third);
        show(22);
        close();
        hold();
        assertTrue(gone("hyperion").contains("Hyperion · salvaged just now"), gone("hyperion").toString());
    }

    @Test void aCopyInAnIslandChestIsStillThereAfterAWarp() {
        hold(SWORD);
        chest(SWORD);
        hold();
        wait(60);
        assertEquals(List.of(), gone("hyperion"));
        game.warp("miniAway", "hub", "Apple", ONE);
        assertEquals(List.of(), gone("hyperion"));
    }

    @Test void onlyAChestCanHaveBeenEmptiedByAPartner() {
        chat("You are playing on profile: Apple (Co-op)");
        hold();
        chest(SWORD);
        hold();
        wait(60);
        chest();
        hold();
        assertEquals(List.of("Heroic Hyperion · last seen 1m ago in the chest at 12 70 -3 · a co-op partner may have moved it"), gone("hyperion"));
        hold(BOW);
        hold();
        assertEquals(List.of("Terminator · last seen just now with you"), gone("terminator"));
    }

    @Test void profilesStayApartAndForgettingForgets() {
        hold(SWORD);
        hold();
        assertEquals(1, gone("hyperion").size());
        warp("dynamic", TWO);
        hold();
        assertEquals(List.of(), gone("hyperion"));
        warp("dynamic", ONE);
        hold();
        assertEquals(1, gone("hyperion").size());
        assertEquals("Forgot where your valuable items were.", game.services().modCommands().run("find forget gone").text());
        assertEquals(List.of(), gone("hyperion"));
        assertEquals("", saved());
    }

    private String saved() {
        return game.kernel().services().get(Trackers.class).tracker(Id.of("items.lost_items")).label("items").orElse("");
    }

    @Test void theMemoryIsBoundedAndSkipsDamagedLines() {
        var ledger = new LostLedger();
        for (int i = 0; i < LostLedger.MOST + 50; i++) {
            ledger.see(new LostItem("p" + i, "HYPERION", "Hyperion", 5, LostPlace.CARRIED, now + i, LostItem.Why.THERE, 0, 0));
        }
        String text = ledger.items(now + 1_000);
        assertEquals(LostLedger.MOST, text.lines().count());
        assertFalse(ledger.knows("p0"));
        assertTrue(ledger.knows("p" + (LostLedger.MOST + 49)));
        String good = text.lines().findFirst().orElseThrow();
        var read = LostLedger.load(good + "\nbroken\n" + good.replace("with_you", "nowhere") + "\n" + good.replace("THERE", "EATEN"),
                "x\ty\n" + now + "\t400\t1\t0\tHyperion", now + 1_000);
        assertEquals(1, read.all().size());
        assertEquals(now + "\t400\t1\t0\tHyperion", read.sales());
        String print = read.all().iterator().next().print();
        read.gone(print, LostItem.Why.UNSEEN, LostPlace.CARRIED, now, now);
        assertEquals("", read.items(now + LostLedger.FORGET_GONE + 1), "old losses are forgotten");
    }
}
