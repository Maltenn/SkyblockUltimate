package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArmorEffectsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("combat.armor_effects.enabled", true);
    private final Map<ValueKey<SkyblockItem>, ValuePublisher<SkyblockItem>> armor = new HashMap<>();
    private ReplayHarness game;
    private RenderLimitRegistry registry;

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("combat.armor_effects"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules.toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", "abc");
        registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void wear(ValueKey<SkyblockItem> slot, String id) {
        armor.computeIfAbsent(slot, key -> game.kernel().services().get(Values.class).publish(key))
                .set(ItemReader.read(Map.of("id", id), "", List.of(), 1).orElseThrow());
    }

    @Test
    void twoPiecesOfAnyTierInEveryCamera() {
        wear(SkyblockValues.ARMOR_CHESTPLATE, "INFERNAL_CRIMSON_CHESTPLATE");
        wear(SkyblockValues.ARMOR_HELMET, "WARDEN_HELMET");
        assertNull(registry.clearView(), "no bonus with one piece");
        wear(SkyblockValues.ARMOR_BOOTS, "CRIMSON_BOOTS");
        var view = registry.clearView();
        for (String kind : ArmorEffects.KINDS) {
            assertTrue(view.hides(kind, 16, true), kind);
            assertTrue(view.hides(kind, 16, false), kind);
        }
        assertFalse(view.hides("minecraft:flame", 25, false));
        assertFalse(view.hides("minecraft:witch", 1, false));
        wear(SkyblockValues.ARMOR_BOOTS, "AURORA_BOOTS");
        assertNull(registry.clearView());
    }

    @Test
    void warningsInARunStay() {
        wear(SkyblockValues.ARMOR_CHESTPLATE, "CRIMSON_CHESTPLATE");
        wear(SkyblockValues.ARMOR_BOOTS, "CRIMSON_BOOTS");
        game.warp("mini2", "dungeon", "Apple", "abc");
        for (String kind : List.of("minecraft:dust", "minecraft:crit", "minecraft:smoke")) {
            assertFalse(registry.clearView().hides(kind, 1, false), kind);
        }
        assertTrue(registry.clearView().hides("minecraft:flame", 1, false));
    }

    @Test
    void offShowsEverything() {
        wear(SkyblockValues.ARMOR_CHESTPLATE, "CRIMSON_CHESTPLATE");
        wear(SkyblockValues.ARMOR_BOOTS, "CRIMSON_BOOTS");
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertNull(registry.clearView());
    }
}
