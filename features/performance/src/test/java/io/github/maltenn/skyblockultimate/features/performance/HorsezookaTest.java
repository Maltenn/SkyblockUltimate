package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HorsezookaTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.horsezooka.enabled", false);
    private ReplayHarness game;
    private RenderLimitRegistry registry;
    private ValuePublisher<SkyblockItem> hand;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        hand = game.kernel().services().get(Values.class).publish(SkyblockValues.HELD_ITEM);
        game.warp("mini1", "rift", "Apple", "abc");
        enable(true);
    }

    private void enable(boolean value) {
        game.kernel().settings().set(ENABLED, value);
        game.kernel().features().refresh();
    }

    private void hold(String id) {
        hand.set(new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    private void assertHiding(long distance) {
        assertEquals(List.of(new RenderLimits.Unridden(Set.of("minecraft:horse"), distance)), registry.unridden());
    }

    private void assertShown() {
        assertTrue(registry.unridden().isEmpty());
    }

    @Test
    void onlyWhileTheHorsezookaIsHeld() {
        assertShown();
        hold("HORSEZOOKA");
        assertHiding(16);
        hold("BERBERIS_BLOWGUN");
        assertShown();
        hold("HORSEZOOKA");
        assertHiding(16);
        hand.clear();
        assertShown();
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.errors().isEmpty());
    }

    @Test
    void readingTheSameItemAgainKeepsOneRule() {
        hold("HORSEZOOKA");
        var rules = registry.unridden();
        hand.clear();
        hold("HORSEZOOKA");
        assertEquals(rules, registry.unridden());
        hold("HORSEZOOKA");
        assertHiding(16);
    }

    @Test
    void otherIslandsKeepTheirHorses() {
        hold("HORSEZOOKA");
        game.warp("mini2", "hub", "Apple", "abc");
        assertShown();
        hold("OTHER");
        hold("HORSEZOOKA");
        assertShown();
        game.warp("mini3", "rift", "Apple", "abc");
        assertHiding(16);
    }

    @Test
    void aWarpInsideTheRiftStartsOver() {
        hold("HORSEZOOKA");
        game.warp("mini2", "rift", "Apple", "abc");
        assertHiding(16);
        hand.clear();
        assertShown();
    }

    @Test
    void offByDefaultAndGoneWhenSwitchedOff() {
        hold("HORSEZOOKA");
        assertHiding(16);
        enable(false);
        assertShown();
        hold("OTHER");
        hold("HORSEZOOKA");
        assertShown();
        game.kernel().settings().reset(ENABLED);
        game.kernel().features().refresh();
        assertShown();
    }

    @Test
    void distanceAppliesAtOnceAndOnlyWhileHeld() {
        hold("HORSEZOOKA");
        game.kernel().settings().set(Horsezooka.DISTANCE, 32L);
        assertHiding(32);
        hand.clear();
        game.kernel().settings().set(Horsezooka.DISTANCE, 8L);
        assertShown();
    }

    @Test
    void anotherFeaturesRuleSurvivesOurs() {
        var other = new RenderLimits.Unridden(Set.of("minecraft:pig"), 5);
        var handle = registry.hideUnridden(other);
        hold("HORSEZOOKA");
        assertEquals(2, registry.unridden().size());
        hand.clear();
        assertEquals(List.of(other), registry.unridden());
        handle.close();
        handle.close();
        assertShown();
        assertThrows(IllegalArgumentException.class, () -> new RenderLimits.Unridden(Set.of(), 0));
    }
}
