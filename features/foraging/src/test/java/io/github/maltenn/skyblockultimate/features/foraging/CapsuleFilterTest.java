package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ItemDisplays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CapsuleFilterTest {
    private static final String PLAIN = "CRITTER_CAPSULE", MASTER = "MASTERFUL_CRITTER_CAPSULE";

    @Test void offUntilAskedAndMasterfulOnlyClose(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var limits = game.kernel().services().get(RenderLimits.class);
        var settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "safari", null));
        assertFalse(limits.current().props().active());
        settings.set(Setting.toggle("foraging.capsule_filter.enabled", false), true);
        game.kernel().features().refresh();
        assertEquals(new ItemDisplays(Set.of(), Set.of(PLAIN, MASTER), 2), limits.current().props().displays());
        assertEquals(Set.of(PLAIN), limits.current().props().groundItems());
        settings.set(CapsuleFilter.FLYING, "always");
        settings.set(CapsuleFilter.NEAR, 4.0);
        assertEquals(new ItemDisplays(Set.of(PLAIN), Set.of(MASTER), 4), limits.current().props().displays());
        settings.set(CapsuleFilter.DROPPED, false);
        assertTrue(limits.current().props().groundItems().isEmpty());
        settings.set(CapsuleFilter.FLYING, "off");
        assertFalse(limits.current().props().active());
        settings.set(CapsuleFilter.FLYING, "near");
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertFalse(limits.current().props().active());
        assertTrue(game.errors().isEmpty());
    }
}
