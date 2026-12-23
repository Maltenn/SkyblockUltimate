package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Tooltips.VanillaEnchant;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnchantDuplicatesTest {
    private static final VanillaEnchant SPEED = new VanillaEnchant("Efficiency", 5, false);
    private static final VanillaEnchant SILK = new VanillaEnchant("Silk Touch", 1, true);
    private static final List<VanillaEnchant> VANILLA = List.of(SPEED, SILK);

    @Test
    void matchesWholeEntriesAndCounts() {
        assertEquals(Set.of(SPEED), EnchantDuplicates.duplicates(List.of("Efficiency V"), VANILLA));
        assertEquals(Set.copyOf(VANILLA), EnchantDuplicates.duplicates(
                List.of("Compact VII 152,004, Efficiency 5, Silk Touch I,"), VANILLA));
    }

    @Test
    void bareNameRequiresAnImplicitLevelOne() {
        var first = new VanillaEnchant("Efficiency", 1, false);
        assertEquals(Set.of(SILK), EnchantDuplicates.duplicates(
                List.of("Silk Touch", "Efficiency"), List.of(first, SILK)));
    }

    @Test
    void preservesOtherLevelsSentencesAndTranslations() {
        assertTrue(EnchantDuplicates.duplicates(List.of(), VANILLA).isEmpty());
        assertTrue(EnchantDuplicates.duplicates(List.of("Efficiency IV", "Grants Efficiency V",
                "Efficiency V increases mining speed.", "Silk Touch II"), VANILLA).isEmpty());
        assertTrue(EnchantDuplicates.duplicates(List.of("Efficiency V"),
                List.of(new VanillaEnchant("Effizienz", 5, false))).isEmpty());
    }

    @Test
    void bookWorksIndependentlyOfLayoutAndStopsOnDisable(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var book = ItemReader.read(ItemReader.parseJson("""
                {"id":"ENCHANTED_BOOK","enchantments":{"efficiency":5}}
                """), "Book", List.of("Efficiency 5", "", "RARE"), 1).orElseThrow();
        var registry = harness.services().tooltips();
        assertFalse(registry.loreEdits(book, false).isEmpty());
        assertEquals(Set.of(SPEED), registry.hiddenEnchantments(book.lore(), VANILLA));
        harness.kernel().settings().set(Setting.toggle("items.enchant_lore.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(registry.loreEdits(book, false).isEmpty());
        assertEquals(Set.of(SPEED), registry.hiddenEnchantments(book.lore(), VANILLA));
        harness.kernel().settings().set(Setting.toggle("items.enchant_duplicates.enabled", true), false);
        harness.kernel().features().refresh();
        assertEquals(0, registry.enchantRevision());
        assertTrue(registry.hiddenEnchantments(book.lore(), VANILLA).isEmpty());
    }
}
