package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class EnchantLoreTest {
    private ReplayHarness harness;
    private SkyblockItem sword;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        sword = ItemReader.read(ItemReader.parseJson("""
                {"id":"SWORD","enchantments":{"sharpness":7,"smite":5,"growth":4,"ultimate_wise":4,"compact":3}}
                """), "Sword", List.of("Sharpness IV, Smite V, Growth IV, Ultimate Wise IV, Compact III",
                "", "RARE SWORD"), 1).orElseThrow();
    }

    @Test
    void customDataWinsAndSettingsInvalidate() {
        var registry = harness.services().tooltips();
        var edits = registry.loreEdits(sword, false);
        assertEquals(1, edits.size());
        var first = edits.getFirst();
        assertSame(first, registry.loreEdits(sword, false).getFirst());
        assertTrue(first.lines().stream().flatMap(line -> line.spans().stream())
                .anyMatch(span -> span.equals(new LoreSpan("Sharpness IV", 0xFFAA00, true, LoreSpan.Role.ENCHANT_MAX))));
        harness.kernel().settings().set(EnchantLore.BOLD_MAX, false);
        assertNotSame(first, registry.loreEdits(sword, false).getFirst());
        harness.kernel().settings().set(Setting.toggle("items.enchant_lore.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(registry.loreEdits(sword, false).isEmpty());
    }

    @Test
    void shiftAndHeldValues() {
        harness.prices().bazaar("ENCHANTMENT_SMITE_7", 41000000, 30).bazaar("ENCHANTMENT_GROWTH_7", 200000, 50);
        var registry = harness.services().tooltips();
        var line = new TooltipLine("To max enchantments: 2 left · 41.2M", TooltipLine.GRAY);
        assertFalse(registry.lines(sword, true).contains(line), "Missing upgrades lists the levels on the same Shift");
        assertTrue(registry.lines(sword, true).stream().anyMatch(l -> l.text().startsWith("Missing upgrades")));
        harness.kernel().settings().set(UpgradeAudit.ENCHANTS, false);
        assertTrue(registry.lines(sword, true).contains(line));
        assertFalse(registry.lines(sword, false).contains(line));
        harness.kernel().settings().set(UpgradeAudit.ENCHANTS, true);
        var book = ItemReader.read(ItemReader.parseJson("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"growth\":4}}"),
                "Enchanted Book", List.of("Growth IV", "", "COMMON"), 1).orElseThrow();
        assertTrue(registry.lines(book, true).stream().anyMatch(l -> l.text().startsWith("To max enchantments: 1 left")),
                "a book is no gear, nothing else says it there: " + registry.lines(book, true));
        var values = harness.session().values();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(sword);
        assertEquals("Ultimate Wise IV", values.get(EnchantLore.ULTIMATE).orElseThrow());
        assertEquals(1L, values.get(EnchantLore.MAX).orElseThrow());
        assertEquals(2L, values.get(EnchantLore.BELOW).orElseThrow());
        assertEquals(41200000L, values.get(EnchantLore.COST).orElseThrow());
        held.clear();
        assertTrue(values.get(EnchantLore.MAX).isEmpty());
        assertTrue(values.get(EnchantLore.BELOW).isEmpty());
        assertTrue(values.get(EnchantLore.COST).isEmpty());
        assertTrue(values.get(EnchantLore.ULTIMATE).isEmpty());
    }

    @Test
    void stackingAttributesInvalidateCachedCountsAndAmbiguityHidesProgress() {
        var registry = harness.services().tooltips();
        for (int count : List.of(200, 350)) {
            var tool = ItemReader.read(Map.of("id", "DRILL", "enchantments", Map.of("compact", 2),
                    "compact_blocks", count), "", List.of("Compact II", "", "RARE DRILL"), 1).orElseThrow();
            var lines = registry.loreEdits(tool, false).getFirst().lines();
            assertEquals("Compact II " + count, lines.getFirst().plain());
            assertEquals("  " + count + " / 500 to III", lines.getLast().plain());
        }
        var ambiguous = ItemReader.read(Map.of("id", "DRILL", "enchantments", Map.of("compact", 2),
                "compact_blocks", 200, "compact_count", 300), "", List.of("Compact II", "", "RARE DRILL"), 1)
                .orElseThrow();
        var lines = registry.loreEdits(ambiguous, false).getFirst().lines();
        assertEquals(1, lines.size());
        assertEquals("Compact II", lines.getFirst().plain());
    }

    @Test
    void itemsShownInChatAreReadFromTheirWords() {
        var registry = harness.services().tooltips();
        var shown = ItemReader.shown("Heroic Hyperion", List.of("Damage: +260", "", "Ultimate Wise V, Sharpness VII, Looting V",
                "Drain IV, Smite V", "", "Ability: Wither Impact  RIGHT CLICK", "", "LEGENDARY DUNGEON SWORD"));
        var edit = registry.loreEdits(shown, false).getFirst();
        assertEquals(2, edit.from());
        assertEquals(4, edit.to());
        assertTrue(edit.lines().stream().flatMap(line -> line.spans().stream())
                .anyMatch(span -> span.equals(new LoreSpan("Sharpness VII", 0xFFAA00, true, LoreSpan.Role.ENCHANT_MAX))));
        for (String pet : List.of("Speed V", "Held Item: Lucky Clover")) {
            var none = ItemReader.shown("[Lvl 100] Bee", List.of("Farming Pet", "", pet + "x", "", "LEGENDARY"));
            assertTrue(registry.loreEdits(none, false).isEmpty());
        }
        var book = ItemReader.shown("Enchanted Book", List.of("Sharpness V", "Increases melee damage dealt by", "30%.", "", "RARE"));
        assertTrue(registry.loreEdits(book, false).getFirst().lines().stream().anyMatch(line -> line.original() == 1),
                "a book keeps what it says");
    }

    @Test
    void unknownPriceDoesNotBecomeZero() {
        harness.kernel().settings().set(UpgradeAudit.ENCHANTS, false);
        assertTrue(harness.services().tooltips().lines(sword, true)
                .contains(new TooltipLine("To max enchantments: 2 left · price unknown", TooltipLine.GRAY)));
        var values = harness.session().values();
        values.publish(SkyblockValues.HELD_ITEM).set(sword);
        assertTrue(values.get(EnchantLore.COST).isEmpty());
    }

    @Test
    void withoutAMarketOnlyWhatIsLeft() {
        harness.prices().bazaar("ENCHANTMENT_SMITE_7", 41000000, 30).bazaar("ENCHANTMENT_GROWTH_7", 200000, 50);
        var values = harness.session().values();
        values.publish(SkyblockValues.HELD_ITEM).set(sword);
        assertEquals(41200000L, values.get(EnchantLore.COST).orElseThrow());
        harness.prices().valuation(Valuation.NPC);
        harness.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(values.get(EnchantLore.COST).isEmpty());
        assertEquals(2L, values.get(EnchantLore.BELOW).orElseThrow());
        harness.kernel().settings().set(UpgradeAudit.ENCHANTS, false);
        assertTrue(harness.services().tooltips().lines(sword, true)
                .contains(new TooltipLine("To max enchantments: 2 left", TooltipLine.GRAY)));
    }
}
