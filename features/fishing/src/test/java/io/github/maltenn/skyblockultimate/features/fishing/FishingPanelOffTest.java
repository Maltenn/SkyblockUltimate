package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The fishing panel switched off: the other fishing features still know that you fish. */
class FishingPanelOffTest {
    private Instant now = Instant.EPOCH;

    @Test
    void aCastStillStartsTheOthers(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().getFirst());
        game.kernel().settings().set(Setting.toggle("fishing.tracker.enabled", true), false);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        Values values = game.kernel().services().get(Values.class);
        assertEquals(Optional.of(false), values.get(FishingTracker.ACTIVE));
        var bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        bobber.set(5L);
        assertEquals(Optional.of(true), values.get(FishingTracker.ACTIVE));
        assertTrue(game.session().mobs().wanted(), "rare sea creatures are looked for");
        bobber.clear();
        now = now.plus(FishingTracker.IDLE);
        game.ticks(100);
        assertEquals(Optional.of(false), values.get(FishingTracker.ACTIVE));
        assertEquals(List.of(), game.errors());
    }
}
