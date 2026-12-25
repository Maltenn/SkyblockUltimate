package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.Terracotta.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TerracottaTest {
    private static final Vec3 HERE = new Vec3(-636, 60, 76);
    private static final String ID = "minecraft:orange_glazed_terracotta";
    private final List<Map<String, Object>> done = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = HERE;
    private long now;
    private int missing = -1;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.terracotta"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("foraging.terracotta_done"), done::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "foraging_2");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    // Different wall directions per row, floor rows in reverse scan order.
    private void read(int wrong) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i < 16; i++) {
            int x = -633 - i % 8;
            int row = i / 8;
            rows.add(new SeenEntity(0, SeenEntity.BLOCK, ID, x, 66 - row, 85,
                    0, 0, null, null, i == missing ? null : (double) row, null));
            double floor = 3 - row;
            if (wrong >= 1 && i == 0) floor = 2;
            if (wrong >= 2 && i == 9) floor = 3;
            if (wrong >= 3 && i == 15) floor = 0;
            rows.addFirst(new SeenEntity(0, SeenEntity.BLOCK, ID, x, 59, 76 - row,
                    0, 0, null, null, floor, null));
        }
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), rows));
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    private void noProgress() {
        assertTrue(values.get(LEFT).isEmpty());
        assertTrue(values.get(CLICKS).isEmpty());
        assertTrue(values.get(SOLVED).isEmpty());
    }

    private void outside() {
        noProgress();
        assertTrue(values.get(AVAILABLE).isEmpty());
        assertTrue(marks().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }

    @Test void labelsProgressAndTimedFinish() {
        assertEquals(Set.of(ID), game.session().mobs().watchedBlocks());
        read(3);
        var labels = marks();
        assertEquals(List.of(
                new Shape.Label(new Vec3(-632.5, 60.2, 76.5), "Right ×1", 0xFF7AA2F7, false, false),
                new Shape.Label(new Vec3(-633.5, 60.2, 75.5), "Left ×1", 0xFFFFFFFF, false, false),
                new Shape.Label(new Vec3(-639.5, 60.2, 75.5), "Right ×2", 0xFF7AA2F7, false, false)), labels);
        assertTrue(values.get(AVAILABLE).orElseThrow());
        assertEquals(3L, values.get(LEFT).orElseThrow());
        assertEquals(4L, values.get(CLICKS).orElseThrow());
        assertFalse(values.get(SOLVED).orElseThrow());
        now = 1000;
        read(3);
        assertSame(labels, marks());
        read(2);
        assertEquals(labels.subList(0, 2), marks());
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals(2L, values.get(CLICKS).orElseThrow());
        now = 2500;
        read(0);
        read(0);
        assertTrue(marks().isEmpty());
        assertTrue(values.get(SOLVED).orElseThrow());
        location("mini1", "hub");
        outside();
        location("mini2", "foraging_2");
        read(0);
        assertEquals(List.of(Map.of("seconds", 2.5)), done);
    }

    @Test void partialAndSettings() {
        read(3);
        var labels = marks();
        missing = 0;
        read(3);
        assertEquals(labels.subList(1, 3), marks());
        noProgress();
        missing = -1;
        read(3);
        game.kernel().settings().set(REVERSE, true);
        assertEquals(List.of("Left ×1", "Right ×1", "Right ×2"), marks().stream().map(s -> ((Shape.Label) s).text()).toList());
        game.kernel().settings().set(LABELS, false);
        read(1);
        assertTrue(marks().isEmpty());
        assertEquals(1L, values.get(LEFT).orElseThrow());
        game.kernel().settings().set(LABELS, true);
        assertEquals(1, marks().size());
        game.kernel().settings().set(Setting.toggle("foraging.terracotta.enabled", true), false);
        game.kernel().features().refresh();
        outside();
    }

    @Test void distanceAndTransfersResetBaseline() {
        read(0);
        assertTrue(values.get(SOLVED).orElseThrow());
        read(2);
        feet = HERE.add(30, 0, 0);
        game.ticks(10);
        outside();
        feet = HERE.add(0, 16, 0);
        game.ticks(10);
        outside();
        feet = HERE;
        game.ticks(10);
        read(0);
        read(2);
        location("mini2", "foraging_2");
        noProgress();
        assertTrue(marks().isEmpty());
        read(0);
        assertTrue(values.get(SOLVED).orElseThrow());
        assertTrue(done.isEmpty());
    }

    @Test void unavailableForgetsPreviousRead() {
        read(2);
        game.session().mobs().blockFacingAvailable(false);
        read(0);
        assertFalse(values.get(AVAILABLE).orElseThrow());
        assertTrue(marks().isEmpty());
        noProgress();
        game.session().mobs().blockFacingAvailable(true);
        read(0);
        assertTrue(values.get(SOLVED).orElseThrow());
        assertTrue(done.isEmpty());
    }
}
