package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.DropOutlines;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.render.DropOutlineRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DropOutlineTest {
    @Test
    void quietRulesFollowSettingsAcrossWarp(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = harness.kernel().services();
        var registry = (DropOutlineRegistry) services.get(DropOutlines.class);
        var settings = services.get(Settings.class);
        var enabled = Setting.toggle("performance.drop_outline.enabled", false);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        harness.ticks(20);
        assertEquals(0, registry.handles());
        settings.set(enabled, true);
        harness.kernel().features().refresh();
        var rules = registry.current();
        assertEquals(24, rules.range());
        assertEquals(40, rules.maxItems());
        assertEquals(0, rules.outline(null));
        assertEquals(0, rules.outline(Rarity.UNCOMMON));
        assertEquals(0xFF5555FF, rules.outline(Rarity.RARE));
        assertEquals(0xFFFFAA00, rules.outline(Rarity.LEGENDARY));
        settings.set(DropOutline.MIN_RARITY, "common");
        settings.set(DropOutline.RANGE, 12L);
        settings.set(DropOutline.MAX_ITEMS, 3L);
        var changed = registry.current();
        assertEquals(0, changed.outline(null));
        assertEquals(0xFFFFFFFF, changed.outline(Rarity.COMMON));
        assertEquals(12, changed.range());
        assertEquals(3, changed.maxItems());
        harness.warp("mini2A", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertEquals(1, registry.handles());
        assertEquals(changed, registry.current());
        settings.set(enabled, false);
        harness.kernel().features().refresh();
        assertEquals(0, registry.handles());
        assertTrue(harness.alerts().isEmpty());
        assertTrue(harness.errors().isEmpty());
    }
}
