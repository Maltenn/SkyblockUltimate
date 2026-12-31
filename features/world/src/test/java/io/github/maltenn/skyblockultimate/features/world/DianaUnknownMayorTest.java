package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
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

/**
 * At every start nobody knows the mayor yet, and the Diana helpers run (PerkFlags). They wait for a spade, a dug
 * burrow or a mythological creature, so a player without a ritual sees nothing of that.
 */
class DianaUnknownMayorTest {
    private long now = 1_000_000;

    @Test
    void aWalkThroughTheHubShowsNothingOfDiana(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var diana = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().value().startsWith("world.diana_")).toList());
        assertTrue(diana.features().size() >= 10, "all of them");
        var game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), diana);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(now / 1000 % 60, 70, 0)); }
        });
        game.showEveryCard();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 mini1A"))));
        assertTrue(game.session().values().get(DianaBurrows.RITUAL).isEmpty(), "nobody knows");
        for (int second = 0; second < 60; second++) {
            now += 1000;
            game.accept(new Facts.Entities("Me", second, 70, 0, List.of(
                    new SeenEntity(1, SeenEntity.MOB, "", 3, 70, 0, .6, 2),
                    new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv1] Graveyard Zombie 100/100❤", 3, 72, 0, .5, 1),
                    new SeenEntity(3, SeenEntity.MOB, "", 9, 70, 0, .6, 2),
                    new SeenEntity(4, SeenEntity.NAME_TAG, "[Lv15] Wolf 250/250❤", 9, 72, 0, .5, 1))));
            game.ticks(20);
        }
        var canvas = new TextCanvas(400, 200);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        assertEquals("", canvas.toString().strip());
        assertEquals(List.of(), game.services().worldShapes().shapes());
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.said());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
