package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArmorColorsTest {
    private ReplayHarness harness;
    private final Map<String, Integer> colors = new HashMap<>();
    private final SkyblockItem fairy = piece(" ", "RARE", "a MYTHIC CHESTPLATE a", "Seller: Example");

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, Instant::now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        colors.put("FAIRY_CHESTPLATE", 0xFF66B2);
        harness.kernel().services().register(ItemUpgrades.class, new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            @Override public OptionalInt defaultColor(String id) {
                return colors.containsKey(id) ? OptionalInt.of(colors.get(id)) : OptionalInt.empty();
            }
        });
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static SkyblockItem piece(String dye, String... lore) {
        return ItemReader.read(Map.of("id", "FAIRY_CHESTPLATE", "dye_item", dye), "", List.of(lore), 1).orElseThrow();
    }

    private List<LoreEdit> edits(SkyblockItem item, int rgb, boolean shift) {
        return harness.services().tooltips().loreEdits(item, shift, OptionalInt.of(rgb));
    }

    private LoreEdit line(SkyblockItem item, int rgb, boolean shift, String expected) {
        var edits = edits(item, rgb, shift);
        assertEquals(1, edits.size());
        var edit = edits.getFirst();
        assertEquals(edit.from(), edit.to());
        assertEquals(1, edit.lines().size());
        assertEquals(expected, edit.lines().getFirst().plain());
        return edit;
    }

    @Test
    void auctionPlacementSwatchAndCache() {
        var edit = line(fairy, 0, false, "■ Spook #000000");
        assertEquals(1, edit.from());
        assertSame(edit, edits(fairy, 0, false).getFirst());
        assertEquals(List.of(0, TooltipLine.GOLD, TooltipLine.GRAY),
                edit.lines().getFirst().spans().stream().map(LoreSpan::rgb).toList());
        line(fairy, 0x1F0030, false, "■ Crystal #1F0030");
        line(fairy, 0x1F0030, true, "■ Crystal #1F0030 · original #FF66B2");
        assertEquals(1, line(piece("", "Damage: +225"), 42, false, "■ Exotic #00002A").from());
    }

    @Test
    void visibilityAndDyes() {
        var dyed = piece("DYE_BLACK_OPAL");
        var settings = harness.kernel().settings();
        assertTrue(edits(fairy, 0xFF66B2, false).isEmpty());
        assertTrue(edits(dyed, 0x0B1C5D, false).isEmpty());
        line(fairy, 0xFF66B2, true, "■ Color #FF66B2");
        line(dyed, 0x0B1C5D, true, "■ Dyed #0B1C5D · original #FF66B2");
        settings.set(ArmorColors.HEX, "always");
        line(dyed, 0x0B1C5D, false, "■ Dyed #0B1C5D");
        settings.set(ArmorColors.HEX, "off");
        assertTrue(edits(dyed, 0x0B1C5D, true).isEmpty());
        line(fairy, 42, true, "■ Exotic #00002A · original #FF66B2");
        settings.set(ArmorColors.UNUSUAL, false);
        assertTrue(edits(fairy, 42, true).isEmpty());
        settings.set(ArmorColors.HEX, "shift");
        assertTrue(edits(fairy, 42, false).isEmpty());
        line(fairy, 42, true, "■ Color #00002A");
    }

    @Test
    void catalogueArrivesDuringHover() {
        colors.clear();
        line(fairy, 42, true, "■ Color #00002A");
        colors.put(fairy.id(), 0xFF66B2);
        line(fairy, 42, true, "■ Exotic #00002A · original #FF66B2");
    }

    @Test
    void alongsideEnchantsAndDetails() {
        var drill = DrillPartsTest.drill(DrillPartsTest.FULL, true);
        colors.put(drill.id(), 1);
        assertEquals(3, edits(drill, 42, false).size());
        assertTrue(harness.errors().isEmpty());
    }

    @Test
    void quietAcrossWarpAndRemovedOnDisable() {
        line(fairy, 42, false, "■ Exotic #00002A");
        harness.warp("mini2B", "dynamic", "Apple", "abc");
        line(fairy, 42, false, "■ Exotic #00002A");
        assertTrue(harness.alerts().isEmpty());
        assertTrue(harness.errors().isEmpty());
        harness.kernel().settings().set(Setting.toggle("items.armor_color.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(edits(fairy, 42, true).isEmpty());
    }
}
