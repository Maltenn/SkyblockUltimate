package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DungeonQualityTest {
    private ReplayHarness harness;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().settings();
    }

    private static SkyblockItem drop(String fields) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"SHADOW_FURY\"," + fields + "}"),
                "Shadow Fury", List.of(), 1).orElseThrow();
    }

    private Optional<SlotDecoration> slot(SkyblockItem item) {
        return harness.services().slotOverlays().decoration(item, Optional.empty());
    }

    private List<TooltipLine> lines(SkyblockItem item) {
        return harness.services().tooltips().lines(item);
    }

    private void refreshSlots() {
        // The registry reuses decorations for one second.
        for (int tick = 0; tick < 20; tick++) {
            harness.services().slotOverlays().tick();
        }
    }

    @Test
    void changesSettingsWhileActive() {
        var item = drop("\"baseStatBoostPercentage\":42,\"item_tier\":7");
        assertEquals(List.of(new TooltipLine("Quality 42/50 · Tier 7 (F7/M4)", TooltipLine.GREEN)), lines(item));
        assertEquals(Optional.of(SlotDecoration.text("42", TooltipLine.GREEN)), slot(item));
        settings.set(DungeonQuality.SLOT_MIN, 45L);
        assertTrue(DungeonQuality.slot(item, settings).isEmpty());
        refreshSlots();
        assertTrue(slot(item).isEmpty());
        var shiny = drop("\"baseStatBoostPercentage\":45,\"item_tier\":7,\"is_shiny\":1");
        assertEquals("Quality 45/50 · Tier 7 (F7/M4) · Shiny", lines(shiny).getFirst().text());
        settings.set(DungeonQuality.TIER, false);
        assertEquals("Quality 45/50 · Shiny", lines(shiny).getFirst().text());
        settings.set(DungeonQuality.TOOLTIP, false);
        assertTrue(lines(shiny).isEmpty());
        assertEquals(Optional.of("45"), slot(shiny).flatMap(SlotDecoration::text));
        settings.set(DungeonQuality.SLOT, false);
        refreshSlots();
        assertTrue(slot(shiny).isEmpty());
    }

    @Test
    void distinguishesMissingZeroAndOutOfRangeRolls() {
        var missing = drop("\"item_tier\":7");
        assertTrue(lines(missing).isEmpty());
        assertTrue(slot(missing).isEmpty());
        for (int roll : List.of(-1, 0, 39, 40, 49, 50, 51)) {
            var item = drop("\"baseStatBoostPercentage\":" + roll);
            int color = switch (roll) {
                case 50 -> TooltipLine.GOLD;
                case 40, 49 -> TooltipLine.GREEN;
                default -> TooltipLine.GRAY;
            };
            assertEquals(List.of(new TooltipLine("Quality " + roll + "/50", color)), lines(item));
            if (roll < 0) {
                assertTrue(slot(item).isEmpty());
            } else {
                assertEquals(Optional.of(SlotDecoration.text(String.valueOf(roll),
                        color == TooltipLine.GRAY ? 0xFFFFFF : color)), slot(item));
            }
        }
        assertEquals("Quality 30/50 · Tier 12",
                lines(drop("\"baseStatBoostPercentage\":30,\"item_tier\":12")).getFirst().text());
    }

    @Test
    void defersToStarsAndPetLevelsRegardlessOfProviderOrder() {
        var starred = drop("\"upgrade_level\":5,\"baseStatBoostPercentage\":30");
        assertTrue(DungeonQuality.slot(starred, settings).isEmpty());
        assertEquals(Optional.of("5"), slot(starred).flatMap(SlotDecoration::text));
        var summary = new TooltipLine("Quality 30/50", TooltipLine.GRAY);
        assertEquals(List.of(summary), DungeonQuality.tooltip(starred, false, settings));
        assertTrue(harness.services().tooltips().lines(starred, true).containsAll(List.of(summary,
                new TooltipLine("Stars are upgrades; quality is the drop roll (+30% base stats)", TooltipLine.GRAY))));
        var pet = ItemReader.read(ItemReader.parseJson("""
                {"id":"PET","petInfo":{"type":"BINGO","tier":"EPIC","exp":62},"baseStatBoostPercentage":42}
                """), "[Lvl 99] Bingo", List.of("EPIC PET"), 1).orElseThrow();
        assertTrue(DungeonQuality.slot(pet, settings).isEmpty());
        assertEquals(Optional.of("99"), slot(pet).flatMap(SlotDecoration::text));
    }

    private static SkyblockItem chestplate(String fields) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"SKELETON_MASTER_CHESTPLATE\"," + fields + "}"),
                "Skeleton Master Chestplate", List.of(), 1).orElseThrow();
    }

    @Test
    void marksOnlyTheSoughtAfterRollAndOnlyWhenAsked() {
        var wanted = chestplate("\"baseStatBoostPercentage\":50,\"item_tier\":10");
        var plain = Optional.of(SlotDecoration.text("50", TooltipLine.GOLD));
        assertEquals(plain, slot(wanted), "off by default");
        settings.set(DungeonQuality.SOUGHT, true);
        refreshSlots();
        assertEquals(plain.map(d -> d.withCorner("M7", TooltipLine.GOLD)), slot(wanted));
        for (String fields : List.of("\"baseStatBoostPercentage\":49,\"item_tier\":10",
                "\"baseStatBoostPercentage\":50,\"item_tier\":9", "\"baseStatBoostPercentage\":50", "\"item_tier\":10")) {
            assertTrue(slot(chestplate(fields)).flatMap(SlotDecoration::corner).isEmpty(), fields);
        }
        assertEquals(plain, slot(drop("\"baseStatBoostPercentage\":50,\"item_tier\":10")), "another item");
    }

    @Test
    void theMarkLeavesStarsAndTheSwitchedOffNumberAlone() {
        settings.set(DungeonQuality.SOUGHT, true);
        var starred = slot(chestplate("\"upgrade_level\":5,\"baseStatBoostPercentage\":50,\"item_tier\":10")).orElseThrow();
        assertEquals(Optional.of("5"), starred.text());
        assertEquals(Optional.of("M7"), starred.corner());
        settings.set(DungeonQuality.SLOT, false);
        refreshSlots();
        var bare = slot(chestplate("\"baseStatBoostPercentage\":50,\"item_tier\":10")).orElseThrow();
        assertEquals(Optional.of("M7"), bare.corner());
    }

    @Test
    void disablingRemovesBothProviders() {
        var item = drop("\"baseStatBoostPercentage\":42");
        assertTrue(slot(item).isPresent());
        settings.set(Setting.toggle("items.dungeon_quality.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(lines(item).isEmpty());
        assertTrue(slot(item).isEmpty());
    }
}
