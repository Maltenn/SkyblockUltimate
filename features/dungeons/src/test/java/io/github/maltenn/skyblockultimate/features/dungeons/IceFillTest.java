package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static io.github.maltenn.skyblockultimate.features.dungeons.IceFill.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IceFillTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.ice_fill"))).toList());
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    private void open() {
        game.accept(tab("10", 2, 1, 0, "Ice Fill: [✦]"));
        game.ticks(5);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertEquals(Set.of(IceScan.ICE, IceScan.PACKED), game.session().mobs().watchedBlocks());
    }

    private List<Map<String, Object>> listen(String suffix) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.ice_fill_" + suffix), events::add);
        return events;
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private List<Shape.Line> lines() {
        return shapes().stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
    }

    private List<SeenEntity> floor(int n, boolean above, Set<Integer> blocked, Set<Integer> walked) {
        var rows = new ArrayList<SeenEntity>();
        int z = n == 3 ? 0 : 4;
        for (int i = 0; i < n * n; i++) {
            String id = walked.contains(i) ? IceScan.PACKED : IceScan.ICE;
            String top = blocked.contains(i) ? "minecraft:stone" : "minecraft:air";
            rows.add(new SeenEntity(0, SeenEntity.BLOCK, id, i % n - n / 2, 62 + n / 2, z + i / n,
                    1, 1, above ? top : null, null));
        }
        return rows;
    }

    private void scan(double x, double y, double z, List<SeenEntity> rows) {
        game.accept(new Facts.Entities("Me", x + .5, y, z + .5, rows));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void stopped() {
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void guidanceProgressSettingsAndDone() {
        var done = listen("done");
        var rows = floor(3, true, Set.of(2, 6), Set.of());
        scan(0, 64, 0, rows);
        stopped();
        open();
        scan(0, 64, 0, rows);
        assertEquals("route", values.get(STATE).orElseThrow());
        assertEquals(1L, values.get(BOARD).orElseThrow());
        assertEquals(6L, values.get(LEFT).orElseThrow());
        assertTrue(values.get(OBSTACLES_READ).orElseThrow());
        assertEquals(6, lines().size());
        assertEquals(3, lines().stream().filter(l -> l.argb() == 0xFF9ECE6A).count());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Outline o && !o.filled()
                && o.box().min().y() == 64 && o.box().max().y() == 64.1));
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Turn")));
        for (var shape : shapes()) {
            assertFalse(switch (shape) {
                case Shape.Outline o -> o.throughWalls();
                case Shape.Line l -> l.throughWalls();
                case Shape.Label l -> l.throughWalls() || l.showDistance();
                default -> true;
            });
        }
        scan(-1, 64, 0, floor(3, true, Set.of(2, 6), Set.of(1)));
        assertEquals(5, lines().size());
        assertEquals(5L, values.get(LEFT).orElseThrow());
        scan(0, 64, 0, rows);
        assertEquals(6, lines().size());
        settings.set(FULL_ROUTE, false);
        settings.set(AHEAD, 1L);
        settings.set(COLOR_NEXT, "abcdef");
        assertEquals(1, lines().size());
        assertEquals(0xFFABCDEF, lines().getFirst().argb());
        settings.set(ROUTE, false);
        assertTrue(shapes().isEmpty());
        settings.set(ROUTE, true);
        assertFalse(shapes().isEmpty());
        game.accept(tab("10", 2, 1, 0, "Ice Fill: [✔]"));
        game.ticks(5);
        assertEquals("done", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 0L)), done);
        stopped();
    }

    @Test
    void wrongTurnOnFiveCanBeRecoveredFromFootstepsAlone() {
        var off = listen("off_route");
        open();
        var rows = floor(5, true, Set.of(), Set.of());
        scan(0, 65, 4, rows);
        int other = lines().getFirst().to().x() < 0 ? 1 : -1;
        scan(other, 65, 4, rows);
        assertEquals(List.of(Map.of("board", 2L, "left", 23L)), off);
        assertEquals("off_route", values.get(STATE).orElseThrow());
        assertEquals(23, lines().size());
        assertEquals(new Vec3(other + .5, 65.02, 4.5), lines().getFirst().from());
        game.ticks(40);
        assertEquals("route", values.get(STATE).orElseThrow());
        scan(0, 65, 3, rows);
        assertEquals(25L, values.get(LEFT).orElseThrow());
    }

    /** The tiles of the drawn route, as places on the five wide floor. */
    private List<Integer> route() {
        var tiles = new ArrayList<Integer>();
        for (var line : lines()) tiles.add(tile(line.from()));
        tiles.add(tile(lines().getLast().to()));
        return tiles;
    }

    private static int tile(Vec3 at) {
        return (int) (at.x() + 2 - .5) + 5 * (int) (at.z() - 4 - .5);
    }

    @Test
    void runningOverSeveralTilesBetweenTwoReadsKeepsTheRoute() {
        var off = listen("off_route");
        open();
        scan(0, 65, 4, floor(5, true, Set.of(), Set.of()));
        var route = route();
        assertEquals(25, route.size());
        for (int at = 0; at < 24; ) {
            int next = at + 1;
            while (next < 24 && next - at < 3 && steps(route.get(at), route.get(next + 1)) == next + 1 - at) next++;
            at = next;
            // The ice under the last two tiles has not changed yet.
            scan(route.get(at) % 5 - 2, 65, 4 + route.get(at) / 5,
                    floor(5, true, Set.of(), Set.copyOf(route.subList(0, Math.max(0, at - 1)))));
            assertEquals(24L - at, values.get(LEFT).orElseThrow());
            assertEquals(at == 24 ? "done" : "route", values.get(STATE).orElseThrow());
            if (at < 24) assertEquals(route.subList(at, 25), route());
        }
        assertEquals(List.of(), off);
    }

    private static int steps(int a, int b) {
        return Math.abs(a % 5 - b % 5) + Math.abs(a / 5 - b / 5);
    }

    @Test
    void anotherWayAroundACornerIsNoticed() {
        var off = listen("off_route");
        open();
        scan(0, 65, 4, floor(5, true, Set.of(), Set.of()));
        var route = route();
        int corner = 1;
        while (steps(route.get(corner - 1), route.get(corner + 1)) != 2
                || route.get(corner + 1) % 5 == route.get(corner - 1) % 5
                || route.get(corner + 1) / 5 == route.get(corner - 1) / 5) corner++;
        for (int i = 1; i < corner; i++) {
            scan(route.get(i) % 5 - 2, 65, 4 + route.get(i) / 5, floor(5, true, Set.of(), Set.copyOf(route.subList(0, i))));
        }
        int before = route.get(corner - 1), after = route.get(corner + 1);
        int other = before + after - route.get(corner);
        var walked = new HashSet<>(route.subList(0, corner));
        walked.add(other);
        scan(after % 5 - 2, 65, 4 + after / 5, floor(5, true, Set.of(), walked));
        assertEquals(1, off.size());
    }

    @Test
    void noRouteAndOldRecordings() {
        open();
        scan(0, 64, 0, floor(3, true, Set.of(2), Set.of()));
        assertEquals("no_route", values.get(STATE).orElseThrow());
        String stuck = values.get(CARD).orElseThrow().hint();
        assertTrue(stuck.endsWith(" · step off the ice to restart") && stuck.length() <= 45, stuck);
        assertTrue(shapes().isEmpty());
        scan(0, 64, 0, floor(3, false, Set.of(), Set.of()));
        assertEquals("unreadable", values.get(STATE).orElseThrow());
        assertTrue(shapes().isEmpty());
        scan(0, 65, 4, floor(5, false, Set.of(), Set.of()));
        assertFalse(values.get(OBSTACLES_READ).orElseThrow());
        assertTrue(values.get(CARD).orElseThrow().hint().contains("room not fully seen"));
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Not sure")));
        assertEquals(24, lines().size());
    }

    @Test
    void leaveAtExitThenPreviewOnlyFirstStep() {
        var done = listen("board_done");
        open();
        var rows = floor(3, true, Set.of(2, 6), Set.of());
        rows.addAll(floor(5, true, Set.of(), Set.of()));
        for (int i : List.of(1, 0, 3, 4, 5, 8, 7)) scan(i % 3 - 1, 64, i / 3, rows);
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertTrue(done.isEmpty());
        scan(0, 64, 3, rows);
        assertEquals(List.of(Map.of("board", 1L, "seconds", 0L)), done);
        assertEquals(1, shapes().size());
        scan(0, 65, 4, rows);
        assertEquals(24, lines().size());
        assertEquals(2L, values.get(BOARD).orElseThrow());
        game.accept(tab("10", 2, 1, 0, "Quiz: [✦]"));
        game.ticks(5);
        stopped();
    }

    @Test
    void bossEntryStopsEvenIfTheTabStillListsAnOpenPuzzle() {
        open();
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getLast()));
        game.accept(tab("20", 3, 1, 0, "Ice Fill: [✦]"));
        game.ticks(5);
        stopped();
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test
    void disableAndLeaveDungeon() {
        open();
        var rows = floor(3, true, Set.of(2, 6), Set.of());
        scan(0, 64, 0, rows);
        assertFalse(shapes().isEmpty());
        var enabled = Setting.toggle("dungeons.ice_fill.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        stopped();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        scan(0, 64, 0, rows);
        assertFalse(shapes().isEmpty());
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "hub", null));
        scan(0, 64, 0, rows);
        stopped();
    }
}
