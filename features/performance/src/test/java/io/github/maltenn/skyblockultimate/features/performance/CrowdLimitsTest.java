package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrowdLimitsTest {
    @Test
    void watchDoesNotHide() {
        var watch = CrowdLimits.watching();
        assertTrue(watch.otherHooks().watch());
        assertFalse(watch.hideChum());
        assertEquals(0, watch.otherHooks().particleRadius());
        assertTrue(RenderPlan.hidden(List.of(
                new RenderPlan.Seen(1, RenderPlan.Kind.FISHING_HOOK, false, "", false, false, true, 3),
                new RenderPlan.Seen(2, RenderPlan.Kind.ARMOR_STAND, true, "", false, false, false, 4)), watch).isEmpty());
    }

    @Test
    void normalizesSettings(@TempDir Path folder) {
        Settings settings = ReplayHarness.withServices(folder, Instant::now).kernel().settings();
        settings.set(FishingCrowd.KEEP_PLAYERS, " Jo , ,jo, SAM ");
        settings.set(FishingCrowd.PARTICLE_IDS, " BuBBle, , Minecraft:SPLASH,mod:Foam ");
        var on = CrowdLimits.on(settings);
        assertTrue(on.hideOtherBobbers() && on.hideChum() && on.otherHooks().watch());
        assertFalse(on.hideBiteMarker());
        assertEquals(2, on.otherHooks().particleRadius());
        assertEquals(Set.of("jo", "sam"), on.otherHooks().keepOwners());
        assertEquals(Set.of("minecraft:bubble", "minecraft:splash", "mod:foam"), on.otherHooks().particles());
        settings.set(FishingCrowd.BOBBERS, false);
        assertFalse(CrowdLimits.on(settings).hideOtherBobbers());
    }
}
