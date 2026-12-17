package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RarityBackgroundTest {
    @Test
    void independentOfStarText(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"HYPERION\",\"upgrade_level\":7}"),
                "Hyperion", List.of("LEGENDARY DUNGEON SWORD"), 1).orElseThrow();
        var overlays = harness.services().slotOverlays();
        assertTrue(overlays.hasBackgroundProviders());
        assertTrue(overlays.background(item, SlotSurface.MENU).isPresent());
        assertEquals(Optional.of("2"), overlays.decoration(item, Optional.empty()).orElseThrow().text());
        harness.kernel().settings().set(Setting.toggle("items.rarity_background.enabled", true), false);
        harness.kernel().features().refresh();
        assertFalse(overlays.hasBackgroundProviders());
        assertTrue(overlays.background(item, SlotSurface.MENU).isEmpty());
        assertEquals(Optional.of("2"), overlays.decoration(item, Optional.empty()).orElseThrow().text());
    }
}
