package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.FishingClutter.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClutterLimitsTest {
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        settings = ReplayHarness.withServices(folder, Instant::now).kernel().settings();
    }

    @Test
    void watchDoesNotHide() {
        var watch = ClutterLimits.WATCH;
        assertTrue(watch.otherHooks().watch());
        assertFalse(ClutterLimits.hides(watch));
        assertEquals(0, watch.otherHooks().particleRadius());
        assertTrue(RenderPlan.hidden(List.of(
                new RenderPlan.Seen(1, RenderPlan.Kind.FISHING_HOOK, false, "", false, false, true, 3),
                new RenderPlan.Seen(2, RenderPlan.Kind.ARMOR_STAND, true, "", false, false, false, 4)), watch).isEmpty());
    }

    @Test
    void independentFiltersAndNormalizedIds() {
        settings.set(CHUM, false);
        settings.set(PARTICLE_RADIUS, 9L);
        settings.set(PARTICLE_IDS, " BuBBle, , Minecraft:SPLASH,mod:Foam,bubble ");
        settings.set(SOUND_GAP_MS, 350L);
        settings.set(SOUND_IDS, " X,mod:y ");
        settings.set(KEEP_PLAYERS, " Jo , ,jo, SAM ");
        var limits = ClutterLimits.from(settings);
        var particles = Set.of("minecraft:bubble", "minecraft:splash", "mod:foam");
        assertTrue(limits.hideOtherBobbers());
        assertFalse(limits.hideChum());
        assertFalse(limits.hideBiteMarker());
        assertEquals(new FishingFocus(particles, 9, Set.of("minecraft:x", "mod:y"), 350), limits.fishingFocus());
        assertEquals(2, limits.otherHooks().particleRadius());
        assertEquals(Set.of("jo", "sam"), limits.otherHooks().keepOwners());
        assertEquals(particles, limits.otherHooks().particles());

        settings.set(OTHER_BOBBERS, false);
        settings.set(PARTICLES, false);
        settings.set(SOUND_GAP_MS, 0L);
        var soundOnly = ClutterLimits.from(settings);
        assertFalse(soundOnly.hideOtherBobbers());
        assertEquals(new FishingFocus(Set.of(), 9, Set.of("minecraft:x", "mod:y"), 0), soundOnly.fishingFocus());

        settings.set(SOUNDS, false);
        assertFalse(ClutterLimits.hides(ClutterLimits.from(settings)));
        settings.set(OWN_CHUM, true);
        var own = ClutterLimits.from(settings);
        assertTrue(ClutterLimits.hides(own));
        assertFalse(own.hideChum());
        assertTrue(own.fishingFocus().hideOwnChum());
    }
}
