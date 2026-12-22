package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SeasonLockedTest {
    @TempDir Path folder;
    private Instant now = SkyblockCalendar.startOfDay(250L * 372 + 341).minusSeconds(97200);

    @Test
    void countdownPerName() {
        var game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var line = new Facts.Chat(GameText.of(SeasonLockedPatterns.LOCKED.examples().getFirst()), false);
        game.accept(line);
        now = now.plusSeconds(29);
        game.accept(line);
        game.accept(new Facts.Chat(GameText.of("Other is only available during the season of Frost!"), false));
        assertEquals(List.of("chat [SBU] Jerry's Workshop opens in 1d 3h"), game.alerts());
        now = now.plusSeconds(1);
        game.accept(line);
        assertEquals(2, game.alerts().size());
        assertEquals(List.of(), game.errors());
    }
}
