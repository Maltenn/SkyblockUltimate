package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkillLevelsTest {
    /** Attributes, Fusion, the Hunting Box and reforge advice ask for a level. */
    @Test
    void levelsAreKnownWithoutTheSkillTracker(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.kernel().settings().set(Setting.toggle("everyday.skill_tracker.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), Stream.of("Info", "Skills:", " Mining 42: 45.2%",
                " Hunting 7: 3%").map(GameText::of).toList()));
        game.ticks(100);
        var values = game.session().values();
        assertEquals(42L, values.get(SkillTracker.MINING_LEVEL).orElseThrow());
        assertEquals(7L, values.get(SkillTracker.HUNTING_LEVEL).orElseThrow());
        assertEquals(List.of(), game.said());
        assertEquals(List.of(), game.errors());
    }
}
