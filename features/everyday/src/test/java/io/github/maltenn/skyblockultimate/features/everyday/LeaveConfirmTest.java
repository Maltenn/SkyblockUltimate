package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LeaveConfirmTest {
    @TempDir Path folder;
    private ReplayHarness game;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        go("mini1", "hub");
    }

    private void go(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
        game.ticks(20);
    }

    private Optional<String> stake() {
        return game.session().values().get(LeaveConfirm.STAKE);
    }

    @Test
    void nothingIsAtStakeOutsideOfRuns() {
        assertEquals(Optional.empty(), stake());
    }

    @Test
    void aRunIsAtStakeUntilItEnds() {
        go("mini2", "dungeon");
        assertEquals(Optional.of("dungeon run"), stake());
        game.services().triggers().fire(Id.of("dungeon.run_finished"), Map.of());
        game.ticks(20);
        assertEquals(Optional.empty(), stake());
        go("mini3", "hub");
        go("mini4DV", "kuudra");
        assertEquals(Optional.of("Kuudra run"), stake());
        game.services().triggers().fire(Id.of("kuudra.run_done"), Map.of());
        assertEquals(Optional.empty(), stake());
        go("mini5DV", "dungeon");
        assertEquals(Optional.of("dungeon run"), stake());
    }

    @Test
    void aSlayerBossIsAtStakeWhileItIsUp() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slay the boss!"))));
        game.ticks(20);
        assertEquals(Optional.of("slayer boss"), stake());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Boss slain!"))));
        game.ticks(20);
        assertEquals(Optional.empty(), stake());
    }
}
