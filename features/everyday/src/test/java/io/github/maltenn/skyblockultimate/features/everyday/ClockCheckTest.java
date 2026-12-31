package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.time.PcClock;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClockCheckTest {
    @Test
    void warnsOncePerStartOfTheGame(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        String profile = "12345678-1234-1234-1234-123456789012";
        game.warp("mini1", "hub", "Apple", profile);
        var off = game.session().values().publish(PcClock.OFF_SECONDS);
        off.set(4L);
        assertEquals(List.of(), told(game));
        off.set(-75L);
        assertEquals(1, told(game).size());
        assertTrue(told(game).getFirst().contains("Your PC clock is 1m 15s slow"));
        off.set(-80L);
        game.warp("mini2", "dynamic", "Apple", profile);
        game.ticks(20);
        assertEquals(1, told(game).size());
        assertEquals(List.of(), game.errors());
    }

    /** The first downloads answer on the title screen, before the player joins. */
    @Test
    void warnsAboutWhatWasSoBeforeJoining(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.session().values().publish(PcClock.OFF_SECONDS).set(-75L);
        game.warp("mini1", "hub", "Apple", "12345678-1234-1234-1234-123456789012");
        game.ticks(20);
        assertEquals(1, told(game).size());
    }

    private static List<String> told(ReplayHarness game) {
        return game.said().stream().filter(s -> s.startsWith("everyday.clock_check ")).toList();
    }
}
