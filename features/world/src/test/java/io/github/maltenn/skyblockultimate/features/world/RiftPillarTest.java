package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftPillarTest {
    private static final Vec3 WOODS = new Vec3(-44.5, 122, 69.5);
    private ReplayHarness game;
    private long now = 1000;
    private Vec3 feet = WOODS;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.warp("mini1A", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        game.kernel().services().get(Values.class).observe(ValueKey.of("sbu.alert.line", String.class), v -> v.ifPresent(lines::add));
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void pillar(Vec3 at) { pillar(7, at); }

    private void pillar(int id, Vec3 at) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), at == null ? List.of() : List.of(
                new SeenEntity(id, SeenEntity.MOB, "minecraft:enderman", at.x(), at.y(), at.z(), .6, 2.9),
                new SeenEntity(id + 100, SeenEntity.NAME_TAG, "Temporal Pillar 100,000/100,000❤", at.x(), at.y() + 3, at.z(), 0, 0))));
        game.ticks(1);
    }

    /** The line of /sbu area without the stretch from the player. */
    private List<Shape.Line> way() {
        return game.services().worldShapes().shapes().stream().filter(s -> s instanceof Shape.Line l
                && (l.argb() & 0xFFFFFF) == 0x7AA2F7).map(s -> (Shape.Line) s).toList();
    }

    @Test
    void theLineLeadsAroundItAndComesBack() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Wizard Tower"))));
        assertTrue(game.services().modCommands().run("area Enigma's Crib").done());
        game.ticks(20);
        var before = way();
        assertTrue(before.size() > 8, "a way: " + before.size());
        Vec3 on = before.get(before.size() / 2).from().add(0, -.6, 0);
        pillar(on);
        game.ticks(20);
        assertNotEquals(before, way());
        for (var line : way().subList(0, Math.max(0, way().size() - 1)))
            assertTrue(line.from().distanceTo(on) > 6.5 && line.to().distanceTo(on) > 6.5, line + " past " + on);
        // Out of sight it is remembered for a moment.
        pillar(null);
        now += 5000;
        game.ticks(20);
        assertNotEquals(before, way());
        now += 6000;
        game.ticks(40);
        assertEquals(before, way());
    }

    @Test
    void onePillarWarnsOnce() {
        pillar(WOODS.add(8, 0, 0));
        assertEquals(1, lines.size());
        // Behind a corner for longer than its place is remembered and the line stays up: the same line again would count.
        pillar(null);
        now += 15_000;
        game.ticks(100);
        pillar(WOODS.add(6, 0, 0));
        assertEquals(1, lines.size());
        pillar(9, WOODS.add(-6, 0, 0));
        assertEquals(2, lines.size(), "another pillar");
    }

    @Test
    void oneLineWhenItIsClose() {
        pillar(WOODS.add(15, 0, 0));
        assertEquals(List.of(), lines);
        pillar(WOODS.add(8, 0, 0));
        pillar(WOODS.add(6, 0, 0));
        assertEquals(List.of("Temporal Pillar close · it takes your Rift Time"), lines);
        feet = WOODS.add(40, 0, 0);
        pillar(WOODS);
        game.ticks(20);
        feet = WOODS.add(8, 0, 0);
        game.kernel().settings().set(RiftPillar.WARN, false);
        pillar(WOODS);
        assertEquals(1, lines.size());
        game.kernel().settings().set(Setting.toggle("world.rift_pillar.enabled", true), false);
        pillar(WOODS);
    }
}
