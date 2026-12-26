package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HollowsLobbyTest {
    private static final long END = 35 * 24_000L;
    private final List<Object> old = new ArrayList<>();
    private ReplayHarness game;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochSecond(1_800_000_000),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.kernel().services().get(Triggers.class).listen(HollowsLobby.OLD, fields -> old.add(fields.get("day")));
        warp("mini1A", "crystal_hollows");
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16").ticks(2);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private long lines() {
        return game.said().stream().filter(s -> s.contains("Old lobby")).count();
    }

    private void unknown() {
        assertTrue(values.get(HollowsLobby.DAY).isEmpty());
        assertTrue(values.get(HollowsLobby.CLOSES).isEmpty());
    }

    @Test void lockThenLagThenLastTenAndShutdown() {
        game.clockSample(19 * 24_000L - 1);
        assertEquals(18L, values.get(HollowsLobby.DAY).orElseThrow());
        assertEquals(321L, values.get(HollowsLobby.CLOSES).orElseThrow());
        game.clockSample(19 * 24_000L);
        assertEquals(19L, values.get(HollowsLobby.DAY).orElseThrow());
        assertEquals(320L, values.get(HollowsLobby.CLOSES).orElseThrow());
        game.clockSample(END - 12_001);
        assertEquals(11L, values.get(HollowsLobby.CLOSES).orElseThrow());
        assertEquals(0, lines());
        game.clockSample(END - 12_000).clockSample(END - 12_040);
        assertEquals(11L, values.get(HollowsLobby.CLOSES).orElseThrow());
        game.clockSample(END - 12_000).clockSample(END);
        assertEquals(35L, values.get(HollowsLobby.DAY).orElseThrow());
        assertEquals(0L, values.get(HollowsLobby.CLOSES).orElseThrow());
        assertEquals(1, lines());
        assertEquals(List.of(19L), old);
    }

    @Test void oncePerServerEvenOnReturnAndOneLineWhenJoiningInLastTen() {
        game.clockSample(END - 60_000).clockSample(END - 59_980);
        assertTrue(game.said().stream().anyMatch(s -> s.contains("Old lobby: closes in ~50m at the latest")));
        warp("mini2A", "hub");
        game.clockSample(END - 6000);
        unknown();
        warp("mini1A", "crystal_hollows");
        game.clockSample(END - 59_000);
        assertEquals(1, lines());
        game.clockSample(END - 12_000);
        assertEquals(2, lines());
        warp("mini3A", "crystal_hollows");
        game.clockSample(END - 6000).clockSample(END - 5800);
        assertEquals(3, lines());
        warp("mini1A", "crystal_hollows");
        game.clockSample(END - 5000);
        assertEquals(3, lines());
        assertEquals(List.of(32L, 34L), old);
    }

    @Test void returningInTheLastTenStillWarnsOnce() {
        game.clockSample(END - 60_000);
        assertEquals(1, lines());
        warp("mini2A", "hub");
        warp("mini1A", "crystal_hollows");
        game.clockSample(END - 9_600).clockSample(END - 9_580);
        assertEquals(2, lines());
        assertTrue(game.said().stream().anyMatch(s -> s.contains("Old lobby: closes in ~8m at the latest")));
        warp("mini2A", "hub");
        warp("mini1A", "crystal_hollows");
        game.clockSample(END - 6000);
        assertEquals(2, lines());
    }

    @Test void missingOrAbsurdAndLegacyGameTime() {
        game.clockSample(0L);
        assertEquals(0L, values.get(HollowsLobby.DAY).orElseThrow());
        game.accept(new Facts.Network(100, 100, null, null, null, null, null, 1_431_000_000L, 99L, null, null, 50));
        unknown();
        game.clockSample(-1L);
        unknown();
        game.clockSample(61 * 24_000L);
        unknown();
        game.clockSample(12 * 24_000L).clockSample(null);
        unknown();
        assertTrue(old.isEmpty());
        assertEquals(0, lines());
    }

    @Test void muteKeepsTriggerAndEarlierDayOnReturnStartsFresh() {
        game.kernel().settings().set(HollowsLobby.WARN, false);
        game.clockSample(END - 6000);
        warp("mini2A", "hub");
        warp("mini1A", "crystal_hollows");
        game.clockSample(20 * 24_000L);
        assertEquals(List.of(34L, 20L), old);
        assertEquals(0, lines());
    }
}
