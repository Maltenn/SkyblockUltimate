package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.BlockOutline.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.PauseGate;
import io.github.maltenn.skyblockultimate.core.item.CatalogItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BlockOutlineTest {
    @Test void followsHeldCategorySettingsAndSession(@TempDir Path folder) throws Exception {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = game.services().blockOutlines();
        var catalog = ItemCatalog.parse("""
                {"items":[{"id":"TWO","material":"IRON_AXE","category":"AXE"}]}
                """.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        game.kernel().services().register(ItemUpgrades.class, new CatalogItemUpgrades(() -> catalog));
        var settings = game.kernel().settings();
        var enabled = Setting.toggle("world.block_outline.enabled", false);
        game.warp("mini1A", "hub", "Apple", "abc");
        assertNull(registry.current());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(registry.current().smooth());
        var held = game.kernel().services().get(Values.class).publish(SkyblockValues.HELD_ITEM);
        settings.set(WHEN, "tools");
        assertNull(registry.current());
        held.set(item("ONE", "SWORD"));
        assertNull(registry.current());
        held.set(item("ONE", "DRILL"));
        assertNotNull(registry.current());
        settings.set(IDS, "OTHER, two");
        assertNull(registry.current());
        held.set(item("TWO", ""));
        settings.set(COLOR, "#123456");
        settings.set(FILL_COLOR, "bad");
        settings.set(STRENGTH, 0L);
        settings.set(FILL, 30L);
        assertEquals(0x123456, registry.current().outline());
        assertEquals(0x408aff, registry.current().fill());
        assertEquals(30, registry.current().fillStrength());
        held.clear();
        assertNull(registry.current());
        settings.set(WHEN, "always");
        assertNull(registry.current());
        settings.set(IDS, "");
        settings.set(NOT_IDS, "one two");
        assertNotNull(registry.current(), "an empty hand is not on the list");
        held.set(item("ONE", "DRILL"));
        assertNull(registry.current());
        held.set(item("THREE", ""));
        assertNotNull(registry.current());
        settings.set(NOT_IDS, "");
        var before = registry.current();
        game.warp("mini2A", "garden", "Apple", "abc");
        assertEquals(before, registry.current());
        assertNotSame(before, registry.current());
        settings.override(PauseGate.SWITCH, true);
        assertNull(registry.current());
        settings.clearOverride(PauseGate.SWITCH);
        assertNotNull(registry.current());
        game.accept(new Facts.Location("mini3", "BEDWARS", null, null, null));
        assertNull(registry.current());
        game.warp("mini4", "hub", "Apple", "abc");
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertNull(registry.current());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static SkyblockItem item(String id, String type) {
        return new SkyblockItem(id, Optional.empty(), "Drill", List.of(), 1, Optional.empty(), type, false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }
}
