package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.SafariHelper.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** The biome of the checklist, from what the game itself calls it down to a guess. */
class SafariBiomesTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final Vec3 SPAWN = new Vec3(-49.5, 68, 22.5);

    private ReplayHarness game;
    private Values values;
    private String biome = "hypixel:torrhus";
    private long now;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                .filter(f -> Set.of("foraging.safari", "foraging.shards").contains(f.id().value())).toList()));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(SPAWN); }
            @Override public Optional<String> biome() { return Optional.ofNullable(biome); }
        });
        values = game.kernel().services().get(Values.class);
        warp("mini1A");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server) {
        game.warp(server, "safari", "Apple", APPLE);
        in(biome);
    }

    private void in(String next) {
        biome = next;
        now += 1000;
        game.ticks(5);
    }

    private String shown() { return values.get(BIOME).orElse(""); }

    private void sidebar(String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + area))));
    }

    private void near(String critter) {
        game.accept(new Facts.Entities("Me", SPAWN.x(), SPAWN.y(), SPAWN.z(),
                List.of(new SeenEntity(1, SeenEntity.NAME_TAG, "\uE087 " + critter, -45, 69, 22.5, .5, 2))));
    }

    @Test void theGameNamesItOnEntry() {
        assertEquals("", shown(), "nothing lives in the centre");
        assertTrue(values.get(BIOME_LEFT).isEmpty());
        assertTrue(values.get(SafariCard.KEY).isEmpty());
        for (var expected : List.of("cavern Cavern", "forest Forest", "haunted Haunted", "icy_caves Icy", "icy Icy")) {
            var id = expected.split(" ");
            in("hypixel:" + id[0]);
            assertEquals(id[1], shown(), "without a critter near, and standing still");
        }
        assertTrue(values.get(BIOME_LEFT).orElseThrow() > 0);
        assertEquals("Icy", values.get(SafariCard.KEY).orElseThrow().area().biome());
    }

    @Test void theSidebarAndTheCrittersComeAfterTheGame() {
        in("hypixel:icy");
        sidebar("Haunted Biome");
        near("Macaw");
        assertEquals("Icy", shown(), "the sidebar comes late");
        in("minecraft:plains");
        assertEquals("Haunted", shown(), "an id we do not know says nothing");
        sidebar("Critter Safari");
        near("Macaw");
        in(null);
        assertEquals("Forest", shown(), "where the critter near lives");
        in("hypixel:torrhus");
        assertEquals("", shown());
        assertTrue(values.get(BIOME_LEFT).isEmpty());
    }

    @Test void aNewVisitForgetsTheLastBiome() {
        in("hypixel:cavern");
        biome = null;
        warp("mini2A");
        assertEquals("", shown());
        in("hypixel:forest");
        assertEquals("Forest", shown());
    }
}
