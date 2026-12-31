package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.alert.NarratorState;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NarratorCheckTest {
    @Test
    void warnsOncePerStartOfTheGame(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        String profile = "12345678-1234-1234-1234-123456789012";
        game.warp("mini1", "hub", "Apple", profile);
        var muted = game.session().values().publish(NarratorState.MUTED);
        game.ticks(20);
        assertEquals(List.of(), told(game));
        muted.set("The narrator is on, but muted");
        assertEquals(1, told(game).size());
        assertTrue(told(game).getFirst().contains("on, but muted"));
        muted.clear();
        muted.set("The narrator is on, but Master Volume is at 0");
        game.warp("mini2", "dynamic", "Apple", profile);
        game.ticks(20);
        assertEquals(1, told(game).size());
        assertEquals(List.of(), game.errors());
    }

    /** The options are read from the title screen on, long before the player joins. */
    @Test
    void warnsAboutWhatWasSoBeforeJoining(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.session().values().publish(NarratorState.MUTED).set("The narrator is on, but muted");
        game.ticks(20);
        assertEquals(List.of(), told(game));
        game.warp("mini1", "hub", "Apple", "12345678-1234-1234-1234-123456789012");
        game.ticks(20);
        assertEquals(1, told(game).size());
        game.warp("mini2", "dynamic", "Apple", "12345678-1234-1234-1234-123456789012");
        game.ticks(20);
        assertEquals(1, told(game).size());
    }

    private static List<String> told(ReplayHarness game) {
        return game.said().stream().filter(s -> s.startsWith("everyday.narrator_check ")).toList();
    }
}
