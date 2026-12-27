package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** One shard is one income on the Earnings card, whichever features count it (docs/everyday.md, "Earnings"). */
class CountedOnceTest {
    private static final String CATCH = "GOOD CATCH! You caught a Water Snake Shard!";

    private ReplayHarness game;
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = Stream.of(new io.github.maltenn.skyblockultimate.features.fishing.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.foraging.GeneratedModule().modules())
                .flatMap(List::stream).toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> now, modules);
        game.prices().bazaar("SHARD_WATER_SNAKE", 12_000, 10_000).name("SHARD_WATER_SNAKE", "Water Snake Shard");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private double coins(String tracker) {
        return game.kernel().services().get(Trackers.class).tracker(Id.of(tracker)).session("coins");
    }

    @Test
    void aFishedShardIsFishingAlone() {
        for (int i = 1; i <= 2; i++) {
            game.accept(new Facts.Chat(GameText.of(CATCH), false));
            game.ticks(2);
            assertEquals(10_000 * i, coins("fishing_profit"));
            assertEquals(0, coins("foraging_shards"));
            now = now.plusSeconds(20);
        }
        game.accept(new Facts.Chat(GameText.of("You caught x2 Water Snake Shards!"), false));
        game.ticks(2);
        assertEquals(40_000, coins("fishing_profit") + coins("foraging_shards"), "one of the two counts it");
    }

    @Test
    void aShardFishingLeavesOutIsAHunt() {
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.features.fishing.FishingTracker.LEAVE_OUT, "Water Snake Shard");
        game.accept(new Facts.Chat(GameText.of(CATCH), false));
        game.ticks(2);
        assertEquals(0, coins("fishing_profit"));
        assertEquals(10_000, coins("foraging_shards"));
    }
}
