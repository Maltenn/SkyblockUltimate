package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ForagingTurnsTest {
    /** One card of a hunt or quest at a time: what runs right now goes first. */
    @Test
    void oneCardAtATime(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "foraging_2", null));
        game.kernel().features().setEverywhere(true);
        assertEquals(List.of(Id.of("foraging.capsule"), Id.of("foraging.lasso"), Id.of("foraging.shard_goals"),
                Id.of("foraging.quests")), game.hud().turns(Id.of("foraging.lasso")));
    }
}
