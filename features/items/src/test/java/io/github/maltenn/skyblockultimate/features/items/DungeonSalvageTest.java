package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DungeonSalvageTest {
    private static final Menu SALVAGE = menu("salvage", "Salvage Items");
    private static final Menu COOKIE = menu("booster_cookie", "Booster Cookie");
    private static final Menu OPHELIA = menu("unknown", "Ophelia");
    private static final TooltipLine KEEP = new TooltipLine("Keep: quality 50/50", TooltipLine.GOLD).asDetail();
    private static final SlotDecoration GREEN = SlotDecoration.highlight(0x6055FF55);
    private static final SlotDecoration RED = SlotDecoration.highlight(0x60FF5555)
            .withCorner("K", TooltipLine.GOLD);
    private final SkyblockItem plain = gear("", 1);
    private final SkyblockItem roll = gear("\"baseStatBoostPercentage\":50,", 1);
    private final SkyblockItem kit = ItemReader.read(ItemReader.parseJson("{\"id\":\"DEFUSE_KIT\"}"),
            "Kit", List.of("COMMON DUNGEON ITEM"), 1).orElseThrow();
    private ReplayHarness harness;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.prices().bazaar("BLADE", 15_000, 12_000).npc("DEFUSE_KIT", 1);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().settings();
    }

    private static Menu menu(String type, String title) {
        return new Menu(type, title, Optional.empty(), 54, List.of());
    }

    private static SkyblockItem gear(String fields, int count) {
        return ItemReader.read(ItemReader.parseJson("{" + fields + "\"id\":\"BLADE\"}"),
                "Blade", List.of("RARE DUNGEON SWORD"), count).orElseThrow();
    }

    private Optional<SlotDecoration> slot(SkyblockItem item, Menu menu) {
        return harness.services().slotOverlays().decoration(item, Optional.ofNullable(menu));
    }

    private boolean hasKeepLine() {
        return harness.services().tooltips().lines(roll).contains(KEEP);
    }

    @Test
    void highlightsOnlyRelevantMenusAndPreservesStars() {
        for (var menu : List.of(SALVAGE, COOKIE, OPHELIA)) {
            assertEquals(GREEN, slot(plain, menu).orElseThrow());
            assertEquals(RED, slot(roll, menu).orElseThrow());
        }
        assertTrue(slot(kit, SALVAGE).isEmpty());
        assertEquals(GREEN, slot(kit, COOKIE).orElseThrow());
        assertEquals(GREEN, slot(kit, OPHELIA).orElseThrow());
        assertEquals(new SlotDecoration(Optional.of("3"), TooltipLine.GOLD, OptionalInt.of(0x60FF5555)).withCorner("K", TooltipLine.GOLD),
                slot(gear("\"upgrade_level\":3,", 1), SALVAGE).orElseThrow());
        assertTrue(slot(plain, menu("unknown", "Chest")).isEmpty());
        assertTrue(slot(plain, menu("unknown", "Ophelia II")).isEmpty());
        assertTrue(slot(plain, null).isEmpty());
        assertEquals(Optional.of("50"), slot(roll, null).flatMap(SlotDecoration::text));
    }

    @Test
    void explainsStackValueAndReadsLiveThresholds() {
        var tips = harness.services().tooltips();
        assertTrue(tips.lines(plain).contains(new TooltipLine("Safe to salvage, worth ~12k", TooltipLine.GREEN)));
        assertTrue(tips.lines(kit).contains(new TooltipLine("Safe to sell", TooltipLine.GREEN)));
        assertTrue(hasKeepLine());
        var pair = gear("", 2);
        assertTrue(tips.lines(pair).contains(new TooltipLine("Safe to salvage, worth ~24k", TooltipLine.GREEN)));
        settings.set(DungeonSalvage.SAFE_VALUE, 24_000L);
        assertTrue(slot(pair, SALVAGE).isEmpty());
        assertTrue(DungeonSalvage.tooltip(pair, settings, harness.prices(), false).isEmpty());
        settings.set(DungeonSalvage.KEEP_QUALITY, 45L);
        var good = gear("\"baseStatBoostPercentage\":48,", 1);
        assertEquals(RED, slot(good, SALVAGE).orElseThrow());
        settings.reset(DungeonSalvage.KEEP_QUALITY);
        harness.ticks(20);
        assertEquals(GREEN, slot(good, SALVAGE).orElseThrow());
        assertTrue(harness.services().itemGuard().check(good, Action.SELL).isEmpty());
    }

    @Test
    void guardsOnlySalesAndSalvagesAndReportsEachStopOnce() {
        var guard = harness.services().itemGuard();
        var events = new ArrayList<Map<String, Object>>();
        harness.kernel().services().get(Triggers.class).listen(DungeonSalvage.BLOCKED_TRIGGER, events::add);
        for (Action action : Action.values()) assertTrue(guard.check(roll, action).isEmpty(), "marked, never asked about");
        settings.set(DungeonSalvage.GUARD, true);
        assertTrue(guard.check(roll, Action.DROP).isEmpty());
        for (Action action : List.of(Action.SALVAGE, Action.SELL)) {
            assertTrue(guard.check(plain, action).isEmpty());
            assertEquals(Optional.of("dungeon drop: quality 50/50"), guard.check(roll, action));
            assertTrue(guard.check(roll, action).isEmpty());
        }
        assertEquals(List.of(Map.of("item", "Blade", "reason", "quality 50/50", "action", "salvage"),
                Map.of("item", "Blade", "reason", "quality 50/50", "action", "sell")), events);
        assertEquals(2L, harness.session().values().get(DungeonSalvage.BLOCKED).orElseThrow());
        assertEquals(1, guard.checkAll(List.of(roll, plain, gear("\"uuid\":\"own\",\"upgrade_level\":1,", 1)), Action.SELL)
                .orElseThrow().protectedStacks(), "the roll was agreed to");
        assertEquals(3L, harness.session().values().get(DungeonSalvage.BLOCKED).orElseThrow());
        assertEquals(3, events.size());
    }

    @Test
    void switchesAreIndependentAndDeactivationRemovesProviders() {
        var guard = harness.services().itemGuard();
        settings.set(DungeonSalvage.GUARD, true);
        settings.set(DungeonSalvage.MARKS, false);
        assertTrue(slot(roll, SALVAGE).orElseThrow().highlight().isEmpty());
        assertTrue(hasKeepLine());
        assertTrue(guard.check(roll, Action.SELL).isPresent());
        settings.set(DungeonSalvage.MARKS, true);
        settings.set(DungeonSalvage.TOOLTIP, false);
        assertEquals(RED, slot(roll, COOKIE).orElseThrow());
        assertFalse(hasKeepLine());
        assertTrue(guard.check(roll, Action.SALVAGE).isPresent());
        settings.set(DungeonSalvage.TOOLTIP, true);
        settings.set(DungeonSalvage.GUARD, false);
        assertTrue(hasKeepLine());
        assertEquals(RED, slot(roll, OPHELIA).orElseThrow());
        assertTrue(guard.check(gear("\"upgrade_level\":2,", 2), Action.SELL).isEmpty());
        settings.set(DungeonSalvage.GUARD, true);
        settings.set(Setting.toggle("items.dungeon_salvage.enabled", true), false);
        harness.kernel().features().refresh();
        assertFalse(hasKeepLine());
        assertTrue(slot(plain, SALVAGE).isEmpty());
        assertTrue(guard.check(roll, Action.SELL).isEmpty());
        assertTrue(harness.session().values().get(DungeonSalvage.BLOCKED).isEmpty());
    }

    @Test
    void keepsWhatTheMuseumMissesUntilItIsDonated() {
        var chains = new MuseumChains(List.of(new MuseumEntry("BLADE", "COMBAT", "STARTER", 1, Optional.empty(), Optional.empty(), List.of("OLD_BLADE"),
                false, false)));
        try (var needs = harness.session().values().publish(MuseumNeeds.KEY)) {
            needs.set(new MuseumNeeds(java.util.Set.of("BLADE"), chains));
            assertEquals(RED, slot(plain, SALVAGE).orElseThrow());
            assertTrue(harness.services().itemGuard().check(plain, Action.SALVAGE).isEmpty(), "a hint, no lock");
            // This very copy was given already.
            assertEquals(GREEN, slot(gear("\"donated_museum\":1,", 1), SALVAGE).orElseThrow());
            // A better reason is named first.
            assertTrue(hasKeepLine());
            settings.set(DungeonSalvage.KEEP_MUSEUM, false);
            harness.ticks(20);
            assertEquals(GREEN, slot(plain, SALVAGE).orElseThrow());
        }
        settings.set(DungeonSalvage.KEEP_MUSEUM, true);
        harness.ticks(20);
        assertEquals(GREEN, slot(plain, SALVAGE).orElseThrow());
    }
}
