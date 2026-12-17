package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TowerPatternsTest {
    static SlotItem item(String... lines) {
        return new SlotItem(17, "minecraft:clock", null, 1, GameText.of("Time Tower VII"),
                List.of(lines).stream().map(GameText::of).toList());
    }

    @Test
    void examplesAndMenu(@TempDir Path folder) {
        for (var pattern : TowerPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var game = ReplayHarness.withServices(folder, Instant::now);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var sky = game.kernel().services().get(SkyblockState.class);
        game.accept(new Facts.MenuOpened(1, GameText.of("Chocolate Factory"), 54));
        assertNull(TowerPatterns.read(sky.menu().orElseThrow()));
        game.accept(new Facts.MenuContents(1, List.of(item(" §aCharges: 2/3", "Next Charge: 5h 12m 3s",
                "Status: ACTIVE 45m 12s"))));
        assertEquals(new TowerPatterns.Reading(2, 3, 18723L, 2712L), TowerPatterns.read(sky.menu().orElseThrow()));
        game.accept(new Facts.MenuContents(1, List.of(item("Charges: 3/3", "Status: INACTIVE"))));
        assertEquals(new TowerPatterns.Reading(3, 3, null, 0L), TowerPatterns.read(sky.menu().orElseThrow()));
        game.accept(new Facts.MenuOpened(2, GameText.of("SkyBlock Menu"), 54));
        game.accept(new Facts.MenuContents(2, List.of(item("Charges: 3/3"))));
        assertNull(TowerPatterns.read(sky.menu().orElseThrow()));
    }
}
