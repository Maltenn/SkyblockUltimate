package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AltarTooltipTest {
    @Test void oneAltarLineAcrossIslandsAndSwitches(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now, Bench.modules().toArray(ModuleDescriptor[]::new));
        var settings = game.kernel().services().get(Settings.class);
        settings.set(Setting.toggle("items.sell_method.enabled", false), true);
        settings.set(Setting.toggle("items.sell_method.npc_only", false), true);
        var sacrifice = Setting.toggle("combat.sacrifice.enabled", true);
        settings.set(sacrifice, true);
        game.prices().npc("ENDER_GAUNTLET", 5000).bazaar("ESSENCE_DRAGON", 6000, 4000);
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"ENDER_GAUNTLET\"}"), "Ender Gauntlet", List.of(), 1).orElseThrow();
        Supplier<List<String>> lines = () -> game.services().tooltips().lines(item).stream().map(line -> line.text())
                .filter(text -> text.contains("Draconic Altar") || text.startsWith("Best sale")).toList();
        game.warp("mini1A", "combat_3", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1, lines.get().size(), lines.get().toString());
        assertTrue(lines.get().getFirst().contains("3 essence"), lines.get().toString());
        settings.set(sacrifice, false);
        game.kernel().features().refresh();
        assertEquals(1, lines.get().size());
        assertTrue(lines.get().getFirst().contains("after tax vs NPC"), lines.get().toString());
        settings.set(sacrifice, true);
        game.kernel().features().refresh();
        settings.set(Setting.toggle("combat.sacrifice.tooltip", true), false);
        assertTrue(lines.get().getFirst().contains("after tax vs NPC"));
        game.prices().bazaar("ESSENCE_DRAGON", 6000, 1000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(lines.get().getFirst().startsWith("Best sale: NPC"));
        assertEquals(List.of(), game.errors());
    }
}
