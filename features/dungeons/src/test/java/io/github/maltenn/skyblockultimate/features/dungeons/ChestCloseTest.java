package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChestCloseTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";

    @Test
    void onlyInARunAndOnlyWhenAskedFor(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var values = game.kernel().services().get(Values.class);
        var settings = game.kernel().settings();
        game.warp("mini1", "dungeon", "Apple", PROFILE);
        assertEquals(Optional.empty(), values.get(ChestClose.ACTIVE), "off by default");
        settings.set(Setting.toggle("dungeons.chest_close.enabled", false), true);
        game.kernel().features().refresh();
        assertEquals(Optional.of("movement"), values.get(ChestClose.ACTIVE));
        settings.set(ChestClose.KEYS, "any");
        assertEquals(Optional.of("any"), values.get(ChestClose.ACTIVE));
        game.warp("mini2", "dungeon_hub", "Apple", PROFILE);
        assertEquals(Optional.empty(), values.get(ChestClose.ACTIVE));
        game.warp("mini3", "dungeon", "Apple", PROFILE);
        assertEquals(Optional.of("any"), values.get(ChestClose.ACTIVE));
        assertEquals(List.of(), game.errors());
    }
}
