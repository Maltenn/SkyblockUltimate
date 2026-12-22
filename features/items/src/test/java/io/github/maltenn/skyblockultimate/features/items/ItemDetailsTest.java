package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ItemDetailsTest {
    private ReplayHarness harness;
    private Instant now = java.time.LocalDate.of(2025, 12, 13).atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant().minusSeconds(1);

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    @Test
    void independentSettingsAndEnchantBlock() {
        var tips = harness.services().tooltips();
        var settings = harness.kernel().settings();
        var drill = DrillPartsTest.drill(DrillPartsTest.FULL, true);
        var edits = tips.loreEdits(drill, false);
        assertEquals(2, edits.size());
        assertTrue(edits.get(0).to() <= edits.get(1).from() || edits.get(1).to() <= edits.get(0).from());
        assertEquals(1, tips.loreEdits(drill, true).size());
        settings.set(ItemDetails.DRILL, false);
        assertEquals(1, tips.loreEdits(drill, false).size());
        var pet = ItemReader.read(Map.of("id", "PET", "petInfo", Map.of("type", "WITCH",
                "tier", "LEGENDARY", "candyUsed", 6)), "", List.of("MAX LEVEL"), 1).orElseThrow();
        assertEquals(1, tips.loreEdits(pet, false).size());
        settings.set(ItemDetails.PET_CANDY, false);
        assertTrue(tips.loreEdits(pet, false).isEmpty());
        var sword = MidasPaidTest.weapon("MIDAS_SWORD", 40e6, 12e6, "Price paid: 52,000,000");
        assertEquals(1, tips.loreEdits(sword, false).size());
        settings.set(ItemDetails.MIDAS, false);
        assertTrue(tips.loreEdits(sword, false).isEmpty());
    }

    @Test
    void eggCacheAndHeldValues() {
        var tips = harness.services().tooltips();
        var egg = EggWalkTest.egg(7420);
        var first = tips.loreEdits(egg, false).getFirst();
        assertSame(first, tips.loreEdits(egg, false).getFirst());
        assertNotSame(first, tips.loreEdits(EggWalkTest.egg(7420), false).getFirst());
        var values = harness.session().values();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(egg);
        assertEquals(7420L, values.get(ItemDetails.BLOCKS).orElseThrow());
        assertEquals(2580L, values.get(ItemDetails.NEXT).orElseThrow());
        held.set(EggWalkTest.egg(100000));
        assertTrue(values.get(ItemDetails.NEXT).isEmpty());
        harness.kernel().settings().set(ItemDetails.EGG, false);
        assertTrue(values.get(ItemDetails.BLOCKS).isEmpty());
        assertTrue(tips.loreEdits(egg, false).isEmpty());
        harness.kernel().settings().set(ItemDetails.EGG, true);
        held.clear();
        assertTrue(values.get(ItemDetails.BLOCKS).isEmpty());
        assertTrue(values.get(ItemDetails.NEXT).isEmpty());
        harness.kernel().settings().set(Setting.toggle("items.details.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(tips.loreEdits(egg, false).isEmpty());
    }

    @Test
    void dateVisibilityCacheAndDayChange() {
        var tips = harness.services().tooltips();
        var values = harness.session().values();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        var item = ItemReader.read(Map.of("id", "STONE", "timestamp", "07/12/25 12:00"), "", List.of(), 1).orElseThrow();
        held.set(item);
        long days = values.get(ItemDetails.AGE).orElseThrow();
        var line = new TooltipLine("Obtained 7 Dec 2025 · " + days + "d old", TooltipLine.GRAY);
        assertTrue(tips.lines(item, false).contains(line.asDetail()));
        harness.kernel().settings().set(ItemDetails.OBTAINED, "always");
        assertTrue(tips.lines(item, false).contains(line));
        now = now.plusSeconds(1);
        assertFalse(tips.lines(item, false).contains(line));
        harness.ticks(21);
        assertEquals(days + 1, values.get(ItemDetails.AGE).orElseThrow());
        harness.kernel().settings().set(ItemDetails.OBTAINED, "off");
        assertTrue(values.get(ItemDetails.AGE).isEmpty());
        assertFalse(tips.lines(item, true).stream().anyMatch(l -> l.text().startsWith("Obtained ")));
        harness.kernel().settings().set(ItemDetails.OBTAINED, "shift");
        held.clear();
        assertTrue(values.get(ItemDetails.AGE).isEmpty());
    }
}
