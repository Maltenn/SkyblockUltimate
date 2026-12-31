package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every island change restarts all features (docs/playtests/2026-12-21.md). What the player sees must not. */
class ItemsWarpTest {
    private static final String ID = "00000000-0000-0000-0000-00000000000";
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private final List<String> lines = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 1_000_000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.prices().name("COAL", "Coal").bazaar("COAL", 6, 4).lowestBin("POTION", 5_000_000);
        values = game.session().values();
        settings = game.kernel().settings();
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        game.services().triggers().listenAll((id, fields) ->
                events.computeIfAbsent(id.value(), ignored -> new ArrayList<>()).add(fields));
        warp(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(int profile) {
        now += 5000;
        game.warp("mini" + now, "hub", profile == 1 ? "Apple" : "Pear", ID + profile);
        game.ticks(100);
    }

    /** The seconds after a warp in which the profile is not known yet. */
    private void arrive() {
        now += 5000;
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini" + now, "SKYBLOCK", null, "hub", null));
        game.ticks(20);
    }

    private void profile(int profile) {
        chat("You are playing on profile: " + (profile == 1 ? "Apple" : "Pear"));
        chat("Profile ID: " + ID + profile);
        game.ticks(100);
    }

    private void coalSack() {
        menu("Mining Sack", slot(11, "Coal", "COAL", 1, "Stored: 100/40,320"));
        game.accept(new Facts.MenuClosed(1));
        now += 120_000;
    }

    private void chat(String text, String... hover) {
        game.accept(new Facts.Chat(GameText.of(text), false, List.of(hover)));
    }

    private void sacks(int amount) {
        chat("[Sacks] +" + amount + " items. (Last 30s.)", "+" + amount + " Coal (Mining Sack)");
        game.ticks(1);
    }

    private void menu(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private static SlotItem slot(int slot, String name, String id, int count, String... lore) {
        return new SlotItem(slot, "minecraft:coal", id, count, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private void disable(String feature) {
        var toggle = Setting.toggle(feature + ".enabled", true);
        settings.set(toggle, false);
        game.kernel().features().refresh();
        settings.set(toggle, true);
        game.kernel().features().refresh();
    }

    private int fired(String id) {
        return events.getOrDefault(id, List.of()).size();
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    @Test
    void lowFuelIsAnnouncedOnce() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ItemReader.read(Map.of("id", "MITHRIL_DRILL_1", "uuid", "d"), "Drill",
                List.of("Fuel: 30/3k"), 1).orElseThrow());
        assertEquals(1, fired("items.low_fuel"));
        warp(1);
        assertEquals(1, fired("items.low_fuel"));
    }

    @Test
    void bazaarSessionAndCancelledOrders() {
        chat("[Bazaar] Buy Order Setup! 5x Coal for 50 coins.");
        chat("[Bazaar] Claimed 5x Coal worth 50 coins bought for 10 each!");
        chat("[Bazaar] Claimed 99 coins from selling 5x Coal at 20 each!");
        chat("[Bazaar] Cancelled! Refunded 5x Coal from cancelling Sell Offer!");
        assertEquals("Coal", get(BazaarFlip.BEST_ITEM));
        warp(1);
        assertEquals(49L, get(BazaarFlip.PROFIT_SESSION));
        assertEquals("Coal", get(BazaarFlip.BEST_ITEM));
        assertEquals("Coal", get(BazaarReorder.ITEM));
        disable("items.bazaar_reorder");
        assertTrue(values.get(BazaarReorder.ITEM).isEmpty());
        chat("[Bazaar] Cancelled! Refunded 5x Coal from cancelling Sell Offer!");
        warp(2);
        assertTrue(values.get(BazaarReorder.ITEM).isEmpty());
        assertTrue(values.get(BazaarFlip.BEST_ITEM).filter("Coal"::equals).isEmpty());
        now += 60 * 60_000;
        warp(1);
        assertTrue(values.get(BazaarReorder.ITEM).isEmpty());
    }

    @Test
    void claimableOrdersAreAnnouncedOncePerGame() {
        chat("[Bazaar] Buy Order Setup! 5x Coal for 50 coins.");
        chat("[Bazaar] Your Buy Order for 5x Coal was filled!");
        warp(1);
        lines.clear();
        warp(1);
        assertTrue(lines.stream().noneMatch(l -> l.contains("ready to claim")), lines.toString());
    }

    @Test
    void sackCountersRunOn() {
        settings.set(SackWatch.ITEMS, "Coal");
        settings.set(SackPins.ITEMS, "Coal");
        menu("Mining Sack", slot(11, "Coal", "COAL", 1, "Stored: 20,000/40,320"));
        game.accept(new Facts.MenuClosed(1));
        sacks(10);
        now += 120_000;
        sacks(20);
        double window = get(SackChanges.WINDOW_NET);
        String pins = get(SackPins.TEXT);
        warp(1);
        assertEquals(30L, get(SackWatch.SESSION));
        assertEquals(window, get(SackChanges.WINDOW_NET));
        assertEquals(pins, get(SackPins.TEXT));
        chat("[Sacks] +4 items. (Last 30s.)");
        warp(1);
        assertEquals(1L, get(SackWatch.UNSEEN));
        assertEquals(4L, get(SackContents.UNACCOUNTED));
        warp(2);
        assertEquals(0L, get(SackWatch.SESSION));
        assertEquals(0L, get(SackWatch.UNSEEN));
        assertTrue(values.get(SackChanges.WINDOW_NET).isEmpty());
        sacks(5);
        disable("items.sack_watch");
        assertEquals(0L, get(SackWatch.SESSION));
    }

    @Test
    void fullSackAlertKeepsItsCooldown() {
        menu("Mining Sack", slot(11, "Coal", "COAL", 1, "Stored: 40,310/40,320"));
        game.accept(new Facts.MenuClosed(1));
        // The next summary reports nothing from before this reading.
        now += 33_000;
        sacks(10);
        assertEquals(1, lines.stream().filter(l -> l.startsWith("Coal sack full")).count(), lines.toString());
        warp(1);
        chat("[Sacks] -5 items. (Last 30s.)", "-5 Coal (Mining Sack)");
        sacks(5);
        assertEquals(1, lines.stream().filter(l -> l.startsWith("Coal sack full")).count(), lines.toString());
    }

    @Test
    void craftPlanCountsOnAndStaysReady() {
        settings.set(ShoppingList.ITEMS, "Frozen Scythe");
        SlotItem[] recipe = {slot(10, "Ice", "ICE", 4), slot(25, "Frozen Scythe", "SCYTHE", 1),
                slot(32, "Supercraft", null, 1, "✔ 12/4 Ice")};
        menu("Frozen Scythe Recipe", recipe);
        chat("You Supercrafted Frozen Scythe x3!");
        assertEquals(1, fired("items.supercraft_plan_ready"));
        warp(1);
        assertEquals(3L, get(CraftSteps.CRAFTED_SESSION));
        menu("Frozen Scythe Recipe", recipe);
        assertEquals(1L, get(CraftSteps.TARGETS_READY));
        assertEquals(1, fired("items.supercraft_plan_ready"));
        // Used up, then ready again: that is news.
        recipe[2] = slot(32, "Supercraft", null, 1, "✖ 1/4 Ice");
        menu("Frozen Scythe Recipe", recipe);
        recipe[2] = slot(32, "Supercraft", null, 1, "✔ 12/4 Ice");
        menu("Frozen Scythe Recipe", recipe);
        assertEquals(2, fired("items.supercraft_plan_ready"));
        warp(2);
        assertEquals(0L, get(CraftSteps.CRAFTED_SESSION));
    }

    @Test
    void sackChangeBeforeTheProfileIsKnownCounts() {
        settings.set(SackWatch.ITEMS, "Coal");
        settings.set(SackPins.ITEMS, "Coal");
        coalSack();
        sacks(10);
        assertTrue(get(SackPins.TEXT).contains("110"), get(SackPins.TEXT));
        arrive();
        sacks(20);
        profile(1);
        assertTrue(get(SackPins.TEXT).contains("130"), get(SackPins.TEXT));
        assertEquals(30L, get(SackWatch.SESSION));
        warp(1);
        assertTrue(get(SackPins.TEXT).contains("130"), "saved once: " + get(SackPins.TEXT));
        arrive();
        sacks(5);
        profile(2);
        assertEquals(5L, get(SackWatch.SESSION), "only the new profile's own change");
        warp(1);
        assertTrue(get(SackPins.TEXT).contains("130"), get(SackPins.TEXT));
    }

    @Test
    void sackOpenedBeforeTheProfileIsKnownIsRead() {
        settings.set(SackPins.ITEMS, "Coal");
        coalSack();
        arrive();
        menu("Mining Sack", slot(11, "Coal", "COAL", 1, "Stored: 700/40,320"));
        profile(1);
        assertTrue(get(SackPins.TEXT).contains("700"), get(SackPins.TEXT));
        game.accept(new Facts.MenuClosed(1));
        warp(1);
        assertTrue(get(SackPins.TEXT).contains("700"), "also saved: " + get(SackPins.TEXT));
    }

    @Test
    void sackLineBeforeTheProfileIsKnownIsNotDoubledAndStaysInTheWindow() {
        sacks(10);
        double before = get(SackChanges.WINDOW_NET);
        arrive();
        assertTrue(game.services().chatFilter().decide("[Sacks] +20 items. (Last 30s.)",
                List.of("+20 Coal (Mining Sack)")).hide());
        sacks(20);
        profile(1);
        assertEquals(before * 3, get(SackChanges.WINDOW_NET));
    }

    @Test
    void pinsAndWatchCountOnWithSackContentsOff() {
        settings.set(SackPins.ITEMS, "Coal");
        settings.set(SackWatch.ITEMS, "Coal");
        coalSack();
        settings.set(Setting.toggle("items.sack_contents.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        sacks(50);
        assertTrue(get(SackPins.TEXT).contains("150"), get(SackPins.TEXT));
        String watch = get(SackWatch.TEXT);
        warp(1);
        assertTrue(get(SackPins.TEXT).contains("150"), get(SackPins.TEXT));
        assertEquals(watch, get(SackWatch.TEXT));
        warp(2);
        assertFalse(get(SackPins.TEXT).contains("150"), get(SackPins.TEXT));
    }

    @Test
    void stackingRateRunsOn() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(drill(152004));
        now += 240_000;
        held.set(drill(156004));
        warp(1);
        assertEquals(60000L, get(EvolvingProgress.HELD_STACKING_PER_HOUR));
        disable("items.evolving");
        assertTrue(values.get(EvolvingProgress.HELD_STACKING_PER_HOUR).isEmpty());
    }

    private static SkyblockItem drill(long blocks) {
        return ItemReader.read(Map.of("id", "DRILL", "uuid", "x", "compact_blocks", blocks,
                "enchantments", Map.of("compact", 7)), "Drill", List.of(), 1).orElseThrow();
    }

    @Test
    void guardCountersRunOn() {
        var potion = ItemReader.read(Map.of("id", "POTION"), "God Potion",
                List.of("Right-click to consume!"), 10).orElseThrow();
        game.kernel().settings().set(Setting.toggle("items.protect_use.enabled", false), true);
        game.kernel().features().refresh();
        assertTrue(game.services().itemGuard().check(potion, Action.USE).isPresent());
        game.kernel().settings().set(ItemProtection.DROP, true);
        assertTrue(game.services().itemGuard().check(potion, Action.DROP).isPresent());
        double kept = get(UseGuard.KEPT);
        warp(1);
        assertEquals(1L, get(UseGuard.BLOCKED));
        assertEquals(kept, get(UseGuard.KEPT));
        assertEquals(1L, get(ItemProtection.BLOCKED));
    }

    @Test
    void fullMinionIsAnnouncedOnce() {
        SlotItem[] full = {slot(1, "Info", null, 1, "Time Between Actions: 14s", "Max Storage: 64"),
                slot(21, "Coal", "COAL", 64)};
        menu("Coal Minion V", full);
        assertEquals(1, fired("items.minion_storage_full"));
        warp(1);
        menu("Coal Minion V", full);
        assertEquals(1, fired("items.minion_storage_full"));
    }

    @Test
    void shoppingListTypedInALobbyWins() {
        settings.set(ShoppingList.ITEMS, "Coal:10");
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("lobby1", "MAIN", null, null, null));
        settings.set(ShoppingList.ITEMS, "Coal:25");
        warp(1);
        assertEquals("Coal:25", settings.get(ShoppingList.ITEMS));
        warp(2);
        assertEquals("", settings.get(ShoppingList.ITEMS));
        warp(1);
        assertEquals("Coal:25", settings.get(ShoppingList.ITEMS));
    }
}
