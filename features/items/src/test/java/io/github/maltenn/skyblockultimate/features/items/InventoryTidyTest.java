package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventoryParts.Part;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.item.InventoryPartRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryTidyTest {
    private ReplayHarness harness;
    private InventoryPartRegistry registry;
    private Settings settings;
    private Values values;


    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        registry = harness.services().inventoryParts();
        settings = harness.kernel().settings();
        values = harness.kernel().services().get(Values.class);

        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        harness.ticks(20);
    }

    private void enable(boolean enabled) {
        settings.set(Setting.toggle("items.inventory_tidy.enabled", false), enabled);
        harness.kernel().features().refresh();
    }

    private void withdrawn() {
        assertEquals(0, registry.handles());
        assertTrue(registry.current().isEmpty());
        assertTrue(values.get(InventoryTidy.ACTIVE).isEmpty());
        assertTrue(values.get(InventoryTidy.AVAILABLE).isEmpty());
    }

    @AfterEach
    void quiet() {
        var notices = harness.services().alerts().log().since(0);
        assertTrue(notices.isEmpty(), notices.toString());
        assertTrue(harness.alerts().isEmpty(), harness.alerts().toString());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void optInAndUpdateOnlyOnChange() {
        withdrawn();
        enable(true);
        assertEquals(1, registry.handles());
        var snapshot = registry.current();
        assertEquals(Set.of(Part.RECIPE_BOOK), snapshot);
        assertTrue(values.get(InventoryTidy.ACTIVE).orElseThrow());
        assertFalse(values.get(InventoryTidy.AVAILABLE).orElseThrow());
        var changes = new ArrayList<Boolean>();
        values.observe(InventoryTidy.ACTIVE, value -> value.ifPresent(changes::add));
        settings.set(InventoryTidy.RECIPE_BOOK, true);
        assertSame(snapshot, registry.current());
        settings.set(InventoryTidy.RECIPE_BOOK, false);
        settings.set(InventoryTidy.RECIPE_BOOK, false);
        assertTrue(registry.current().isEmpty());
        assertFalse(values.get(InventoryTidy.ACTIVE).orElseThrow());
        assertEquals(List.of(false), changes);
        registry.report(Part.RECIPE_BOOK, true);
        harness.ticks(20);
        assertTrue(values.get(InventoryTidy.AVAILABLE).orElseThrow());
        registry.report(Part.RECIPE_BOOK, false);
        harness.ticks(20);
        assertFalse(values.get(InventoryTidy.AVAILABLE).orElseThrow());
        settings.set(InventoryTidy.RECIPE_BOOK, true);
        assertEquals(snapshot, registry.current());
        enable(false);
        withdrawn();
    }

    /** Its own switch below the feature, off until asked for, and independent of the book. */
    @Test
    void theCraftingGridIsAChoiceOfItsOwn() {
        assertFalse(InventoryTidy.CRAFTING_GRID.defaultValue());
        settings.set(InventoryTidy.CRAFTING_GRID, true);
        withdrawn();
        enable(true);
        assertEquals(Set.of(Part.RECIPE_BOOK, Part.CRAFTING_GRID), registry.current());
        registry.report(Part.RECIPE_BOOK, true);
        harness.ticks(20);
        assertFalse(values.get(InventoryTidy.AVAILABLE).orElseThrow());
        registry.report(Part.CRAFTING_GRID, true);
        harness.ticks(20);
        assertTrue(values.get(InventoryTidy.AVAILABLE).orElseThrow());
        settings.set(InventoryTidy.RECIPE_BOOK, false);
        assertEquals(Set.of(Part.CRAFTING_GRID), registry.current());
        assertTrue(values.get(InventoryTidy.ACTIVE).orElseThrow());
        harness.warp("mini2B", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertEquals(1, registry.handles());
        assertEquals(Set.of(Part.CRAFTING_GRID), registry.current());
        settings.set(InventoryTidy.CRAFTING_GRID, false);
        assertTrue(registry.current().isEmpty());
        assertFalse(values.get(InventoryTidy.ACTIVE).orElseThrow());
        enable(false);
        withdrawn();
    }

    @Test
    void warpsReplaceTheHandleQuietly() {
        enable(true);
        for (String mode : List.of("dynamic", "mining_3")) {
            harness.warp("mini2B", mode, "Apple", "123456781234123412341234567890ab").ticks(20);
            assertEquals(1, registry.handles());
            assertEquals(Set.of(Part.RECIPE_BOOK), registry.current());
            assertTrue(values.get(InventoryTidy.ACTIVE).orElseThrow());
        }
    }
}
