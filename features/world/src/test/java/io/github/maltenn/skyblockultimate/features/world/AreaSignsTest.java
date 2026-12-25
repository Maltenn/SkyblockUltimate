package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.world.PathHit;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AreaSignsTest {
    private ReplayHarness game;
    private long now;
    private Vec3 feet;
    /** Signs in this direction from the player are behind a wall. */
    private boolean wall;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<PathHit> pathHit(List<Vec3> points) {
                return wall ? Optional.of(new PathHit(0, points.getFirst(), points.getFirst())) : Optional.empty();
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("galatea");
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void warp(String mode) {
        game.warp("mini2B", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        area("Somewhere Else");
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
    }

    private void on() { game.kernel().settings().set(AreaGuide.SIGNS, true); }

    private void at(String island, Kind kind, String name) {
        var p = AreaPlaces.on(island).stream().filter(place -> place.kind() == kind && place.name().equals(name))
                .findFirst().orElseThrow().points().getFirst();
        feet = new Vec3(p.x() + .5, p.y(), p.z() + 5.5);
    }

    private List<Shape.Label> signs() {
        now += 500;
        game.ticks(10);
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).toList();
    }

    private List<String> names() { return signs().stream().map(Shape.Label::text).toList(); }

    @Test
    void theNearestThreeInSightUntilVisited() {
        String first = AreaPlaces.on("galatea").stream().filter(p -> p.kind() == Kind.AREA).findFirst().orElseThrow().name();
        at("galatea", Kind.AREA, first);
        assertTrue(signs().isEmpty(), "off by default");
        on();
        var names = names();
        assertEquals(first, names.getFirst());
        assertEquals(3, names.size());
        assertEquals(3, names.stream().distinct().count());
        assertTrue(signs().stream().noneMatch(Shape.Label::throughWalls));
        wall = true;
        assertTrue(signs().isEmpty());
        wall = false;
        area(first);
        assertFalse(names().contains(first));
        area("Somewhere Else");
        assertFalse(names().contains(first), "visited, also without a saved entrance");
        warp("galatea");
        assertFalse(names().contains(first));
        feet = null;
        assertTrue(signs().isEmpty());
        game.kernel().settings().set(AreaGuide.SIGNS, false);
        assertTrue(signs().isEmpty());
    }

    @Test
    void housesOnlyOnRequestAndNothingFarOrOnAlpha() {
        warp("hub");
        at("hub", Kind.INSIDE, "Blacksmith");
        on();
        assertFalse(names().contains("Blacksmith"));
        game.kernel().settings().set(AreaGuide.SIGNS_SMALL, true);
        assertTrue(names().contains("Blacksmith"));
        game.accept(new Facts.HypixelHello("ALPHA"));
        assertTrue(signs().isEmpty());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        assertTrue(names().contains("Blacksmith"));
        feet = new Vec3(5000, 70, 5000);
        assertTrue(signs().isEmpty());
    }

    @Test
    void thePlaceTheLineLeadsToHasItsOwnMark() {
        warp("hub");
        at("hub", Kind.AREA, "Farm");
        feet = feet.add(0, 0, 15);
        on();
        assertTrue(farmSign());
        assertTrue(game.services().modCommands().run("area farm").done());
        assertFalse(farmSign());
        assertTrue(game.services().modCommands().run("area off").done());
        assertTrue(farmSign());
    }

    /** By its colour, as the mark of the line has the same name. */
    private boolean farmSign() {
        return signs().stream().anyMatch(sign -> sign.text().equals("Farm") && (sign.argb() & 0xFFFFFF) == 0xD8E2FF);
    }

    @Test
    void fadesWithDistance() {
        assertEquals(0xFF, AreaSigns.alpha(3));
        assertEquals(0x50, AreaSigns.alpha(40));
        assertTrue(AreaSigns.alpha(20) > AreaSigns.alpha(30));
    }
}
