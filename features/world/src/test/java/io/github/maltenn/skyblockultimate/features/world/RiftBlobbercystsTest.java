package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftBlobbercystsTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> appeared = new ArrayList<>(), cleared = new ArrayList<>();

    @BeforeEach void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_blobbercysts"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules);
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(RiftBlobbercysts.MARK, "name");
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(RiftBlobbercysts.APPEARED, appeared::add);
        game.services().triggers().listen(RiftBlobbercysts.CLEARED, cleared::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "rift", null));
        area("Colosseum");
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    /** A body drawn as a player with its profile name. */
    private void read(Object... idNameX) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i < idNameX.length; i += 3) {
            int id = (Integer) idNameX[i];
            double x = (Integer) idNameX[i + 2];
            rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", x, 64, 0, 1, 2, "npc", 1L, 5., 5.));
            rows.add(new SeenEntity(id, SeenEntity.NPC_NAME, (String) idNameX[i + 1], x, 64, 0, 0, 0));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test void onlyBlobbercystsInTheColosseum() {
        assertTrue(game.session().mobs().wanted());
        read(1, "Blobbercyst ", 4, 2, "Bacte", 6, 3, "Blobbercyst ", 9, 4, "Blobbercyst ", 40);
        assertEquals(2L, values.get(RiftBlobbercysts.COUNT).orElseThrow());
        assertEquals(4.0, values.get(RiftBlobbercysts.DISTANCE).orElseThrow());
        assertEquals(List.of(Map.of("count", 2L)), appeared);
        var outlines = shapes().stream().filter(Shape.Outline.class::isInstance).map(Shape.Outline.class::cast).toList();
        assertEquals(2, outlines.size());
        assertTrue(outlines.stream().noneMatch(Shape.Outline::throughWalls), "never through walls");
        assertNotEquals(outlines.get(0).argb(), outlines.get(1).argb(), "the nearest one stands out");
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Blobbercyst · 2 left")));
        game.kernel().settings().set(RiftBlobbercysts.MARK, "outline");
        assertTrue(shapes().stream().noneMatch(Shape.Label.class::isInstance));
        read(1, "Blobbercyst ", 4);
        read(2, "Bacte", 6);
        assertTrue(shapes().isEmpty());
        assertTrue(cleared.isEmpty(), "one missed read is not the end");
        read(2, "Bacte", 6);
        assertEquals(List.of(Map.of("count", 2L)), cleared);
        assertTrue(values.get(RiftBlobbercysts.COUNT).isEmpty());
        assertEquals(1, appeared.size());
    }

    @Test void quietElsewhere() {
        read(1, "Blobbercyst ", 4);
        area("Wyld Woods");
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(RiftBlobbercysts.COUNT).isEmpty());
        assertTrue(cleared.isEmpty(), "leaving is not a win");
    }
}
