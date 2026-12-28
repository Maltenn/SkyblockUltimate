package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishingBaitTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private static SkyblockItem stack(String id, int count, String... lore) {
        return new SkyblockItem(id, Optional.empty(), BaitReadings.name(id), List.of(lore), count,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }

    private void inventory(int count) {
        replay.kernel().events().post(new InventorySnapshot(count == 0 ? Map.of() : Map.of(8, stack("FISH_BAIT", count))));
    }

    private List<Map<String, Object>> listen(String event) {
        var fired = new ArrayList<Map<String, Object>>();
        replay.services().triggers().listen(Id.of("fishing.bait_" + event), fired::add);
        return fired;
    }

    private void rod(String... lore) {
        values.publish(SkyblockValues.HELD_ITEM).set(stack("FISHING_ROD", 1, lore));
    }

    @Test
    void renamedBaitsKeepTheirOldIds() {
        // Feesh BaitUtils.kt: live names Basic/Epic/Legendary Bait, ids MINNOW/DARK/LIGHT_BAIT.
        assertEquals("DARK_BAIT", BaitReadings.id("Epic Bait"));
        assertEquals("MINNOW_BAIT", BaitReadings.id("Basic Bait"));
        assertEquals("LIGHT_BAIT", BaitReadings.id("Legendary Bait"));
        assertEquals("OBFUSCATED_FISH_1_SILVER", BaitReadings.id("Obfuscated-1 SILVER"));
        assertEquals("SPOOKY_BAIT", BaitReadings.id("Spooky Bait"));
        assertEquals("Epic Bait", BaitReadings.name("DARK_BAIT"));
        assertEquals("Whale Bait", BaitReadings.name("WHALE_BAIT"));
    }

    @Test
    void selectionAndStacks() {
        var slots = Map.of(0, stack("PEST_BAIT", 1), 1, stack("FISH_BAIT", 24),
                8, stack("HOT_BAIT", 12), 22, stack("FISH_BAIT", 40));
        assertEquals("FISH_BAIT", BaitReadings.selected(null, Map.of(0, slots.get(0), 1, slots.get(1))));
        replay.kernel().events().post(new InventorySnapshot(slots));
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(stack("FISHING_ROD", 1));
        assertEquals("Hot Bait", values.get(FishingBait.TYPE).orElseThrow());
        var changed = listen("changed");
        held.set(stack("FISHING_ROD", 1, "Selected Bait: Fish Bait", "Bait Remaining: 1,000"));
        assertEquals(1064L, values.get(FishingBait.LEFT).orElseThrow());
        assertEquals(List.of(Map.of("from", "Hot Bait", "to", "Fish Bait")), changed);
    }

    @Test
    void rateExcludesBreakAndDecreasesDoNotChargeTwice() {
        inventory(60);
        rod();
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(0L);
        hook.set(5L);
        hook.clear();
        inventory(59);
        assertEquals(59L, values.get(FishingBait.LEFT).orElseThrow());
        now = now.plusSeconds(10);
        hook.set(0L);
        hook.clear();
        now = now.plusSeconds(181);
        hook.set(0L);
        assertEquals(6.0, values.get(FishingBait.RATE).orElseThrow());
        assertEquals(58 / 6.0, values.get(FishingBait.MINUTES).orElseThrow());
        assertTrue(FishingTracker.content(values::get).toString().contains("Fish Bait 58"));
    }

    @Test
    void lowRearmsOnlyAboveHysteresisAndEmptyWaitsForReturn() {
        replay.kernel().settings().set(FishingBait.WARN_AT, 64L);
        var low = listen("low");
        var empty = listen("empty");
        inventory(0);
        rod();
        assertEquals(0, empty.size()); // holding a rod is not fishing
        inventory(64);
        assertEquals(0, low.size());
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(0L);
        inventory(96);
        inventory(63);
        assertEquals(1, low.size());
        inventory(97);
        inventory(64);
        assertEquals(2, low.size());
        inventory(0);
        hook.set(0L);
        hook.clear();
        hook.set(0L);
        assertEquals(1, empty.size());
        inventory(1);
        inventory(0);
        assertEquals(2, empty.size());
    }

    @Test
    void minutesCanWarnBeforeCount() {
        var low = listen("low");
        inventory(102);
        rod();
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(0L);
        hook.clear();
        now = now.plusSeconds(3);
        hook.set(0L);
        assertEquals(List.of(Map.of("type", "Fish Bait", "minutes", 5.0, "left", 100L)), low);
    }

    @Test
    void liquidOverridesIslandBothWays() {
        var fired = listen("mismatch");
        inventory(20);
        rod();
        var liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        liquid.set("lava");
        liquid.clear();
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("HOT_BAIT", 21))));
        liquid.set("water");
        assertEquals(List.of(Map.of("type", "Hot Bait", "place", "water")), fired, "Fish Bait is as fast in lava");
    }

    /** Live lore: "Can only be used in Jerry's Workshop." and "Only works in the Crystal Hollows." */
    @Test
    void baitThatWorksOnOneIslandOnly() {
        var fired = listen("mismatch");
        rod();
        var liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        for (String bait : List.of("ICE_BAIT", "WORM_BAIT", "FROZEN_BAIT")) {
            replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack(bait, 21))));
            liquid.set("water");
            liquid.clear();
        }
        assertEquals(List.of(Map.of("type", "Ice Bait", "place", "Only in Jerry's Workshop"),
                Map.of("type", "Worm Bait", "place", "Only in the Crystal Hollows"),
                Map.of("type", "Frozen Bait", "place", "Only in Jerry's Workshop")), fired);
        fired.clear();
        replay.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "winter", null));
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("ICE_BAIT", 21))));
        liquid.set("water");
        assertEquals(List.of(), fired);
    }

    @Test
    void festivalAndIslandFallbackOnlyWarnOnce() {
        var fired = listen("mismatch");
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("SHARK_BAIT", 21))));
        rod();
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(0L);
        hook.set(1L);
        hook.clear();
        hook.set(1L);
        hook.clear();
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("HOT_BAIT", 21))));
        hook.set(1L);
        assertEquals(List.of(Map.of("type", "Shark Bait", "place", "Outside Fishing Festival"),
                Map.of("type", "Hot Bait", "place", "water")), fired);
    }

    private void tab(String... lines) {
        List<GameText> entries = new ArrayList<>();
        entries.add(GameText.of("Info"));
        for (String line : lines) entries.add(GameText.of(line));
        replay.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    /** Without the tab's Event widget the calendar and the mayor say that a festival is on. */
    @Test
    void festivalFromTheCalendar() {
        var fired = listen("mismatch");
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.LATE_SUMMER, 23));
        replay.election(Optional.of(new Election.Snapshot("Foxy", "events",
                List.of(new Election.Perk("Extra Event", "Schedules an extra §bFishing Festival §7event during the year.")),
                Optional.empty(), Election.Term.at(now).year(), now, List.of(), false)));
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("SHARK_BAIT", 21))));
        rod();
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(1L);
        assertEquals(List.of(), fired);
        hook.clear();
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("SPOOKY_BAIT", 21))));
        hook.set(1L);
        assertEquals(List.of(Map.of("type", "Spooky Bait", "place", "Outside Spooky Festival")), fired);
    }

    @Test
    void festivalFromTheTabEventWidgetOnlyWhileItEnds() {
        var fired = listen("mismatch");
        // Live recording 2026-12-14: the upcoming festival in the tab Event widget.
        tab("Event: Fishing Festival", " Starts In: 4h", "", "Minions: 31/31");
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("SHARK_BAIT", 21))));
        rod();
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(1L);
        assertEquals(List.of(Map.of("type", "Shark Bait", "place", "Outside Fishing Festival")), fired);
        hook.clear();
        fired.clear();
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("FISH_BAIT", 21))));
        tab("Event: Fishing Festival", " Ends In: 59m", "", "Minions: 31/31");
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("SHARK_BAIT", 21))));
        hook.set(1L);
        assertEquals(List.of(), fired);
    }

    @Test
    void sackUsesStoredCountAndLiveReserveSupersedesIt() {
        inventory(15);
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(stack("FISHING_ROD", 1));
        replay.accept(new Facts.MenuOpened(1, GameText.of("Bait Sack"), 54));
        replay.accept(new Facts.MenuContents(1, List.of(new SlotItem(0, "minecraft:cod", "FISH_BAIT", 1,
                GameText.of("Fish Bait"), List.of(GameText.of("Stored: 1,200/20,160"))))));
        replay.accept(new Facts.MenuClosed(1));
        assertEquals(1215L, values.get(FishingBait.LEFT).orElseThrow());
        held.set(stack("FISHING_ROD", 1, "Bait: Fish Bait", "Bait Remaining: 1,199"));
        assertEquals(1214L, values.get(FishingBait.LEFT).orElseThrow());
    }

    private void profile(int n) {
        replay.accept(new Facts.Chat(GameText.of("Profile ID: " + n + "91d6a3b-23ea-4541-80b5-771facc73b16"), false));
    }

    @Test
    void bagFrozenUntilCloseAndScopedToProfile() {
        profile(6);
        inventory(22);
        rod();
        replay.accept(new Facts.MenuOpened(1, GameText.of("Bait Bag"), 54));
        replay.accept(new Facts.MenuContents(1, List.of(new SlotItem(0, "minecraft:cod", "FISH_BAIT", 12,
                GameText.of("Fish Bait"), List.of()))));
        inventory(99);
        assertEquals(22L, values.get(FishingBait.LEFT).orElseThrow());
        assertTrue(values.get(FishingBait.BAG).isEmpty());
        replay.accept(new Facts.MenuClosed(1));
        assertEquals(34L, values.get(FishingBait.LEFT).orElseThrow());
        profile(8);
        inventory(22);
        assertTrue(values.get(FishingBait.BAG).isEmpty());
        profile(6);
        inventory(22);
        assertEquals(12L, values.get(FishingBait.BAG).orElseThrow());
    }

    @Test
    void fallbackWithoutSnapshotUsesHeldStackAndGains() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(stack("FISH_BAIT", 3));
        held.set(stack("FISHING_ROD", 1));
        replay.kernel().events().post(new ItemGained("FISH_BAIT", "FISH_BAIT", "Fish Bait", 7));
        assertEquals(10L, values.get(FishingBait.LEFT).orElseThrow());
    }

    @Test
    void lateAlphaSignalDropsTheMainSackCount() {
        replay.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        inventory(15);
        rod();
        replay.accept(new Facts.MenuOpened(1, GameText.of("Bait Sack"), 54));
        replay.accept(new Facts.MenuContents(1, List.of(new SlotItem(0, "minecraft:cod", "FISH_BAIT", 1,
                GameText.of("Fish Bait"), List.of(GameText.of("Stored: 1,200/20,160"))))));
        replay.accept(new Facts.MenuClosed(1));
        assertEquals(1215L, values.get(FishingBait.LEFT).orElseThrow());
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("alpha.hypixel.net"))));
        inventory(15);
        assertEquals(15L, values.get(FishingBait.LEFT).orElseThrow());
    }

    private void preview(int left) {
        replay.kernel().events().post(new InventorySnapshot(Map.of(
                8, stack("FISH_BAIT", 1, "Bait Remaining: " + left))));
    }

    @Test
    void castsThatCatchNothingDoNotWearTheCountDown() {
        rod();
        preview(100);
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        for (int i = 0; i < 30; i++) {
            hook.set(0L);
            now = now.plusSeconds(6);
            hook.clear();
            preview(100);
        }
        assertEquals(101L, values.get(FishingBait.LEFT).orElseThrow());
    }

    @Test
    void baitIsPaidWhenUsedAndGivenBackWhenItReturns() {
        replay.prices().bazaar("FISH_BAIT", 50, 30);
        var tracker = replay.services().trackers().tracker(FishingProfit.TRACKER);
        rod();
        preview(100);
        preview(99); // not fishing
        assertEquals(0, tracker.session(FishingProfit.BAIT_USED));
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(0L);
        preview(98);
        assertEquals(1, tracker.session(FishingProfit.BAIT_USED));
        assertEquals(50, tracker.session(FishingProfit.BAIT_COST));
        hook.clear();
        preview(99); // caught nothing
        assertEquals(0, tracker.session(FishingProfit.BAIT_USED));
        assertEquals(0, tracker.session(FishingProfit.BAIT_COST));
        preview(163); // a refill
        preview(100); // a stack taken out
        hook.set(0L);
        preview(99);
        hook.clear();
        assertEquals(1, tracker.session(FishingProfit.BAIT_USED));
        inventory(12); // the preview is gone, another way to count
        assertEquals(1, tracker.session(FishingProfit.BAIT_USED));
    }
}
