package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DyeParticlesTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.dye_particles.enabled", false);
    private ReplayHarness game;
    private RenderLimitRegistry registry;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", "abc");
        registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
    }

    private static SkyblockItem piece(String dye) {
        return ItemReader.read(Map.of("id", "FAIRY_CHESTPLATE", "dye_item", dye), "", List.of(), 1).orElseThrow();
    }

    private void wear(Map<Integer, SkyblockItem> slots) {
        game.kernel().events().post(new WornSnapshot(slots));
    }

    @Test
    void eachRuleKeepsItsOwnRangeAndClosesIndependently() {
        wear(Map.of(38, piece("DYE_SPIRIT")));
        var close = registry.clearView(RenderLimits.ClearView.allExcept(
                java.util.Set.of("minecraft:bubble", "minecraft:crit"), 1.5));
        var view = registry.clearView();
        assertTrue(view.hides("minecraft:bubble", 4));
        assertFalse(view.hides("minecraft:bubble", 4.01));
        assertTrue(view.hides("minecraft:flame", 2.25));
        assertFalse(view.hides("minecraft:flame", 2.26));
        assertFalse(view.hides("minecraft:crit", 1));
        assertFalse(view.hides("minecraft:flame", Double.NaN));
        close.close();
        assertFalse(registry.clearView().hides("minecraft:flame", 1));
        assertTrue(registry.clearView().hides("minecraft:bubble", 4));
        wear(Map.of());
        assertNull(registry.clearView());
    }

    @Test
    void onlyTheDyeThatIsWornAndOnlyCloseBy() {
        assertNull(registry.clearView());
        wear(Map.of(38, piece("DYE_SLUDGE")));
        assertTrue(registry.clearView().hides("minecraft:copper_fire_flame", 4));
        assertFalse(registry.clearView().hides("minecraft:copper_fire_flame", 4.1));
        assertFalse(registry.clearView().hides("minecraft:bubble", 1));
        wear(Map.of(39, piece("DYE_SPIRIT"), 36, piece("DYE_SPOOKY")));
        assertFalse(registry.clearView().hides("minecraft:copper_fire_flame", 1));
        assertTrue(registry.clearView().hides("minecraft:bubble", 1));
        assertTrue(registry.clearView().hides("minecraft:sculk_soul", 1));
        wear(Map.of(38, piece("DYE_AURORA")));
        assertNull(registry.clearView());
    }

    @Test
    void theDistanceAndTheSwitchCountAtOnce() {
        wear(Map.of(38, piece("DYE_SLUDGE")));
        game.kernel().settings().set(DyeParticles.DISTANCE, 5L);
        assertTrue(registry.clearView().hides("minecraft:copper_fire_flame", 25));
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertNull(registry.clearView());
        assertTrue(game.errors().isEmpty());
    }

    @Test
    void aWarpWaitsForTheNextReading() {
        wear(Map.of(38, piece("DYE_SLUDGE")));
        game.warp("mini2", "hub", "Apple", "abc");
        wear(Map.of(38, piece("DYE_SLUDGE")));
        assertTrue(registry.clearView().hides("minecraft:copper_fire_flame", 1));
    }
}
