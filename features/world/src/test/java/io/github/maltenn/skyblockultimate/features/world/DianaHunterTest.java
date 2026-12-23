package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The first walk through the Hub during Diana's event, without a spade or a Griffin (#1118). */
class DianaHunterTest {
    private ReplayHarness game;
    private long now;

    private void see(int id) {
        now += 1000;
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(id, SeenEntity.MOB, "", 6, 64, 0, .6, 2),
                new SeenEntity(id + 1, SeenEntity.NAME_TAG, "[Lv90] Minos Inquisitor 12.4M/40M❤", 6, 66, 0, .5, 1))));
        game.ticks(20);
    }

    private String hud() {
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @Test
    void everythingStaysSilentUntilASpadeIsHeld(@TempDir Path folder) {
        var world = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(world.id(), world.dependsOn(), world.features().stream()
                        .filter(feature -> feature.id().value().startsWith("world.diana_")).toList()));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        see(1);
        game.accept(new Facts.Chat(GameText.of("Party > Bob: x: 84, y: 64, z: 0 | Minos Inquisitor"), false));
        see(1);
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.services().worldShapes().shapes());
        assertFalse(hud().contains("Inquisitor"), hud());

        Values values = game.kernel().services().get(Values.class);
        values.publish(SkyblockValues.HELD_ITEM).set(DianaGearReadTest.item("ANCESTRAL_SPADE", "SPADE"));
        see(1);
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        see(5);
        assertTrue(hud().contains("Inquisitor"), hud());

        game.warp("mini2B", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        see(9);
        assertFalse(game.services().worldShapes().shapes().isEmpty(), "another profile, the spade still in hand");
        assertEquals(List.of(), game.errors());
    }
}
