package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.world.ToolKeyRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FarmKeysTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.farm_keys.enabled", false);
    private ReplayHarness game;
    private ToolKeyRegistry keys;
    private Values values;
    private ValuePublisher<SkyblockItem> held;

    @BeforeEach
    void start(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var only = garden.features().stream().filter(f -> f.id().equals(Id.of("garden.farm_keys"))).toList();
        assertEquals(RulesRating.GREY, only.getFirst().rating());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(garden.id(), garden.dependsOn(), only));
        keys = game.services().toolKeys();
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.ticks(1);
    }

    private void enable(boolean on) {
        game.kernel().settings().set(ENABLED, on);
        game.kernel().features().refresh();
        game.ticks(1);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty(), "the platform tells about keys, the feature is silent");
    }

    @Test
    void offUntilAsked() {
        held.set(ToolCheckTest.tool("MELON_DICER", 10));
        assertFalse(keys.wanted());
        enable(true);
        assertTrue(keys.holding());
        enable(false);
        assertFalse(keys.wanted());
    }

    @Test
    void onlyFarmingToolsCount() {
        enable(true);
        assertFalse(keys.holding(), "an empty hand");
        for (String tool : List.of("MELON_DICER_3", "THEORETICAL_HOE_WHEAT_1", "FUNGI_CUTTER", "BASIC_GARDENING_HOE", "SAM_SCYTHE")) {
            held.set(ToolCheckTest.tool(tool, 10));
            assertTrue(keys.holding(), tool);
        }
        for (String other : List.of("SKYMART_VACUUM", "ROD_OF_THE_SEA", "ASPECT_OF_THE_VOID", "SPRAYONATOR")) {
            held.set(ToolCheckTest.tool(other, 10));
            assertFalse(keys.holding(), other);
        }
        held.clear();
        assertFalse(keys.holding());
        values.publish(EquipmentSnapshot.KEY).set(new EquipmentSnapshot(Map.of("gloves", "SUNS_GRASP"), true));
        assertTrue(keys.holding(), "Sun's Grasp farms with an empty hand");
    }

    @Test
    void leavingTheGardenEndsIt() {
        enable(true);
        held.set(ToolCheckTest.tool("MELON_DICER", 10));
        assertTrue(keys.holding());
        island("hub");
        assertFalse(keys.wanted());
        island("garden");
        assertTrue(keys.holding());
        game.warp("mini2B", "garden", "Apple", "123456781234123412341234567890ab").ticks(5);
        assertTrue(keys.holding());
    }
}
