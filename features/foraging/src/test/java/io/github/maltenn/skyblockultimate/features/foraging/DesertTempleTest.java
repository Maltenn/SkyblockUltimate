package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.DesertTemple.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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

class DesertTempleTest {
    private static final List<String> COLOURS = List.of("pink", "magenta", "purple", "blue", "light_blue",
            "cyan", "green", "lime", "yellow", "orange", "red", "brown");
    private final List<Map<String, Object>> wrong = new ArrayList<>(), opened = new ArrayList<>(), done = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = new Vec3(-612, 43, 227);
    private long now;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.desert_temple"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("foraging.temple_wrong"), wrong::add);
        game.services().triggers().listen(Id.of("foraging.temple_open"), opened::add);
        game.services().triggers().listen(Id.of("foraging.temple_done"), done::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "foraging_3");
        area("Desert Temple");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void area(String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of("\u23e3 " + area))));
    }

    private void read(boolean wheel) {
        List<SeenEntity> rows = new ArrayList<>();
        int i = 0;
        for (int n = 1; n <= COLOURS.size(); n++) {
            for (int j = 0; j < n; j++, i++) {
                rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:" + COLOURS.get(n - 1) + "_stained_glass",
                        -618 + i % 13, 42, 224 + i / 13, 0, 0, null, null));
            }
        }
        if (wheel) rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:white_stained_glass",
                -612, 47, 233, 0, 0, null, null));
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), rows));
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    private void press(String colour) {
        game.kernel().events().post(new BlockUsed("minecraft:stone_button", TempleSpots.BUTTONS.get(colour), now += 500));
    }

    private void empty() {
        assertTrue(marks().isEmpty());
        for (var key : List.of(ORDER, NEXT, PRESSED, TIES, OTHER, OPEN)) assertTrue(values.get(key).isEmpty());
    }

    @Test void progressWrongAndFinish() {
        assertEquals(16, game.session().mobs().watchedBlocks().size());
        read(false);
        assertTrue(values.get(OPEN).isEmpty());
        assertEquals(String.join(",", COLOURS), values.get(ORDER).orElseThrow());
        assertEquals(12, marks().size());
        int[][] xy = {{-610,48},{-610,47},{-610,46},{-611,45},{-612,45},{-613,45},
                {-614,46},{-614,47},{-614,48},{-613,49},{-612,49},{-611,49}};
        for (int i = 0; i < xy.length; i++) {
            assertTrue(marks().contains(new Shape.Label(new Vec3(xy[i][0] + .5, xy[i][1] + .2, 232.7),
                    Integer.toString(i + 1), i == 0 ? 0xFF7AA2F7 : 0xFFFFFFFF, false, false)));
        }
        press("pink");
        read(true);
        assertEquals(0x80A9B1D6, ((Shape.Label) marks().getFirst()).argb());
        assertEquals(0xFF7AA2F7, ((Shape.Label) marks().get(1)).argb());
        assertEquals(2L, values.get(NEXT).orElseThrow());
        press("blue");
        assertEquals(List.of(Map.of("expected", "magenta", "pressed", "blue")), wrong);
        assertEquals(0L, values.get(PRESSED).orElseThrow());
        COLOURS.forEach(this::press);
        assertEquals(List.of(Map.of("presses", 12L)), done);
        assertTrue(values.get(NEXT).isEmpty());
        assertEquals(12, marks().size());
        now += 500;
        read(false);
        read(false);
        assertTrue(marks().isEmpty());
        assertTrue(values.get(OPEN).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 6.0)), opened);
        read(true);
        assertFalse(values.get(OPEN).orElseThrow());
        assertEquals(1L, values.get(NEXT).orElseThrow());
        assertEquals(0L, values.get(PRESSED).orElseThrow());
    }

    @Test void incompleteReadKeepsOrderAndCannotOpenDoor() {
        read(true);
        feet = feet.add(15, 0, 0);
        read(false);
        assertEquals(12, marks().size());
        assertTrue(opened.isEmpty());
        feet = feet.add(-15, 0, 0);
        read(false);
        assertEquals(List.of(Map.of()), opened);
    }

    @Test void arrowsOnlyNearStatues() {
        feet = TempleSpots.ROOM;
        area("Torrhus Springs");
        read(false);
        assertEquals(16, marks().size());
        for (var statue : TempleSpots.STATUES) {
            var from = statue.corner().add(.5, .5, .5);
            assertTrue(marks().contains(new Shape.Label(from.add(0, .8, 0), statue.name(), 0xFFC0CAF5, false, false)));
            assertTrue(marks().contains(new Shape.Line(from, statue.target().add(.5, .5, .5), 0xFFFFFFFF, false)));
        }
        assertEquals(12, marks().stream().filter(s -> s instanceof Shape.Line line && !line.throughWalls()).count());
        game.kernel().settings().set(STATUES, false);
        assertTrue(marks().isEmpty());
        game.kernel().settings().set(STATUES, true);
        feet = TempleSpots.FLOOR;
        read(true);
        assertTrue(marks().stream().noneMatch(Shape.Line.class::isInstance));
    }

    @Test void areaDistanceAndIslandReleaseDemand() {
        read(true);
        area("Spring Path");
        empty();
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        area("Torrhus Springs");
        read(true);
        feet = feet.add(40, 0, 0);
        read(true);
        empty();
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        feet = TempleSpots.FLOOR;
        area("Desert Temple");
        read(true);
        assertEquals(12, marks().size());
        location("mini1", "hub");
        empty();
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }

    @Test void sidebarServerAndRangeChanges() {
        read(true);
        press("pink");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m2B"), GameText.of("\u23e3 Desert Temple"))));
        empty();
        read(false);
        assertEquals(0L, values.get(PRESSED).orElseThrow());
        assertTrue(values.get(OPEN).isEmpty());
        feet = feet.add(16, 0, 0);
        game.kernel().settings().set(RANGE, 12L);
        empty();
        assertFalse(game.session().mobs().wanted());
        feet = TempleSpots.FLOOR;
        game.ticks(6);
        assertTrue(game.session().mobs().wanted());
        read(true);
        assertEquals(12, marks().size());
    }

    @Test void settingsAndServerReset() {
        read(true);
        var settings = game.kernel().settings();
        settings.set(FLOOR, false);
        assertTrue(marks().isEmpty());
        assertTrue(values.get(ORDER).isPresent());
        settings.set(PROGRESS, false);
        settings.set(FLOOR, true);
        press("pink");
        assertTrue(marks().stream().allMatch(s -> s instanceof Shape.Label label && label.argb() == 0xFFFFFFFF));
        settings.set(PROGRESS, true);
        press("pink");
        location("mini2", "foraging_3");
        empty();
        area("Desert Temple");
        read(false);
        assertEquals(1L, values.get(NEXT).orElseThrow());
        assertTrue(opened.isEmpty());
        settings.set(Setting.toggle("foraging.desert_temple.enabled", true), false);
        game.kernel().features().refresh();
        empty();
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }
}
