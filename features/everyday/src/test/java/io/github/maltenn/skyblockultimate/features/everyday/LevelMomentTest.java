package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LevelMomentTest {
    @Test
    void readsBothLines() {
        assertEquals(Optional.of(new Moment(Kind.LEVEL_UP, "Farming", "3", "4", 4, 60)), LevelMoment.moment("Farming III➜IV", null));
        assertEquals(Optional.of(new Moment(Kind.LEVEL_UP, "SkyBlock level", "299", "300", 300, 0)),
                LevelMoment.moment("Level 299 ➜ 300", "SkyBlock level"));
        assertEquals(Optional.of(new Moment(Kind.LEVEL_UP, "Taming", "", "1", 1, 60)), LevelMoment.moment("Taming I", null));
        assertEquals(Optional.of(new Moment(Kind.LEVEL_UP, "Combat", "49", "50", 50, 60)), LevelMoment.moment("Combat XLIX➜L", null));
        assertEquals(Optional.of(new Moment(Kind.LEVEL_UP, "SkyBlock level", "402", "403", 403, 0)),
                LevelMoment.moment("Level 402 ➡ [403]", "SkyBlock level"));
        assertEquals(Optional.empty(), LevelMoment.moment("Farming", null));
    }

    @Test
    void showsLevelsButNoCollectionAndNothingWhenOff(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", "12345678-1234-1234-1234-123456789012");
        chat(game, "  SKILL LEVEL UP Farming III➜IV");
        chat(game, "  SKYBLOCK LEVEL UP Level 11➜12");
        chat(game, "  COLLECTION LEVEL UP Cobblestone III➜IV");
        assertEquals(List.of(new Moment(Kind.LEVEL_UP, "Farming", "3", "4", 4, 60),
                new Moment(Kind.LEVEL_UP, "SkyBlock level", "11", "12", 12, 0)), game.services().moments().waiting());
        chat(game, "                             Level 402 ➡ [403]");
        assertEquals(2, game.services().moments().waiting().size(), "a level without its heading is something else");
        chat(game, "                          SKYBLOCK LEVEL UP");
        chat(game, "                             Level 402 ➡ [403]");
        chat(game, "                             Level 402 ➡ [403]");
        assertEquals(new Moment(Kind.LEVEL_UP, "SkyBlock level", "402", "403", 403, 0),
                game.services().moments().waiting().getLast());
        game.kernel().settings().set(LevelMoment.LOOK, "off");
        chat(game, "  SKILL LEVEL UP Mining III➜IV");
        assertEquals(3, game.services().moments().waiting().size());
        game.kernel().settings().reset(LevelMoment.LOOK);
        game.kernel().settings().set(Setting.toggle("everyday.level_moment.enabled", true), false);
        game.kernel().features().refresh();
        chat(game, "  SKILL LEVEL UP Mining III➜IV");
        assertEquals(3, game.services().moments().waiting().size());
        assertEquals(List.of(), game.errors());
    }

    private static void chat(ReplayHarness game, String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }
}
