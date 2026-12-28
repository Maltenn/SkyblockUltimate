package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Someone who just installed the mod is left in peace (docs/settings-search.md, section 4): during the live
 * recordings, with the preset a new player starts with (Everything) and with Balanced, few cards show at once and little speaks up. When this fails, a feature became
 * louder: run {@code ./gradlew :bench:firstHours} to see which.
 */
class FirstHoursTest {
    private static final int MOST_CARDS = 3;
    /** Three cards at once are fine for a moment, not as a habit. */
    private static final double MOST_CROWDED = 0.05;
    private static final double MOST_SAID_A_MINUTE = 1;

    /** Everything is what a new player gets; players from before the presets have Balanced. */
    @ParameterizedTest
    @ValueSource(strings = {Presets.EVERYTHING, Presets.BALANCED})
    void aNewPlayerIsLeftInPeace(String level, @TempDir Path folder) throws IOException {
        List<String> problems = new ArrayList<>();
        int seconds = 0;
        double crowded = 0;
        long said = 0;
        for (Path file : FirstHours.files(Path.of(System.getProperty("sbu.recordings")))) {
            String name = file.getFileName().toString();
            FirstHours.Seen seen = FirstHours.watch(Recording.read(file), Files.createDirectory(folder.resolve(name)), level);
            assertEquals(List.of(), seen.errors(), name);
            if (seen.most() > MOST_CARDS) {
                problems.add(name + ": " + seen.most() + " cards at once " + seen.crowds());
            }
            if (seen.count("banner") > 0) {
                problems.add(name + ": a banner in quiet play " + seen.said());
            }
            // Small notices are off until the player wants them (Marc, round 17); their news is a gray line in chat.
            if (seen.perCard().containsKey("sbu.alert.toast")) {
                problems.add(name + ": a small notice by default, " + seen.words().get("sbu.alert.toast"));
            }
            seconds += seen.seconds();
            crowded += seen.over(MOST_CARDS - 1) * seen.seconds();
            said += seen.said().size();
        }
        assertTrue(seconds > 600, "the recordings hold play on SkyBlock");
        if (crowded / seconds > MOST_CROWDED) {
            problems.add(MOST_CARDS + " cards at once for " + Math.round(100 * crowded / seconds) + " % of the time");
        }
        if (said * 60.0 / seconds > MOST_SAID_A_MINUTE) {
            problems.add(said + " alerts in " + seconds / 60 + " minutes");
        }
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
    }

    /** Opening the settings starts the features of every other island for a moment (FeatureManager.introduce). */
    @Test
    void openingTheSettingsIsSilentAndQuick(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now, Bench.modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000");
        game.ticks(40);
        int said = game.said().size();
        long start = System.nanoTime();
        game.kernel().features().introduce();
        long millis = (System.nanoTime() - start) / 1_000_000;
        game.ticks(40);
        assertEquals(List.of(), game.said().subList(said, game.said().size()));
        assertEquals(List.of(), game.errors());
        System.out.println("Features of other islands started once: " + millis + " ms");
        assertTrue(millis < 2000, millis + " ms");
    }

    /** The title screen does it a little per tick, before any server is joined; the settings then find it done. */
    @Test
    void theTitleScreenStartsThemBeforehand(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now, Bench.modules().toArray(ModuleDescriptor[]::new));
        int ticks = 0;
        for (boolean done = false; !done; ticks++) {
            done = game.kernel().features().introduce(4_000_000);
            game.ticks(1);
        }
        System.out.println("Features started on the title screen in " + ticks + " ticks");
        assertTrue(ticks > 1, "spread over ticks");
        assertTrue(game.kernel().features().introduce(0), "nothing left for the settings screen");
        assertEquals(List.of(), game.said());
        assertEquals(List.of(), game.errors());
        game.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000");
        game.ticks(40);
        assertEquals(List.of(), game.errors());
    }
}
