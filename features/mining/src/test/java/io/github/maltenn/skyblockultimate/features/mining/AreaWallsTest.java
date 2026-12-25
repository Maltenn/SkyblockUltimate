package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.AreaWalls.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AreaWallsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private SettingsPersistence disk;
    private Values values;
    private long now;
    private int enters, near, reads;
    private Vec3 feet;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("mining.area_walls")))
                .findFirst().orElseThrow();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature)));
        settings = game.kernel().settings();
        game.showEveryCard();
        settings.set(RANGE, 16L);
        disk = new SettingsPersistence(game.kernel().settings(), folder.resolve("settings.json"), Runnable::run, message -> fail(message));
        disk.load();
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { reads++; return Optional.ofNullable(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        game.services().triggers().listen(Id.of("mining.hollows_zone_entered"), data -> enters++);
        game.services().triggers().listen(Id.of("mining.hollows_border_near"), data -> near++);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crystal_hollows");
        area("Jungle");
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, mode, null));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m12B"), GameText.of("⏣ " + name))));
    }

    private void job(String state) {
        var lines = List.of("               Info", "Area: Crystal Hollows", "Commissions:", " Goblin Slayer: " + state);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private void walk(double x, double y, double z, int samples) {
        feet = new Vec3(x, y, z);
        for (int i = 0; i < samples; i++) {
            now += 200;
            game.ticks(4);
        }
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private ZoneCard card() { return values.get(CARD).orElseThrow(); }
    private String next() { return values.get(NEXT).orElseThrow(); }

    @AfterEach void silent() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    @Test void crossingAndRearm() {
        walk(400, 100, 400, 1);
        assertTrue(shapes().isEmpty());
        assertSame(Element.EMPTY, card().render(false));
        assertNotSame(Element.EMPTY, card().render(true));
        walk(510, 100, 400, 12);
        assertEquals(13, reads);
        assertFalse(shapes().isEmpty());
        assertEquals("Mithril Deposits", next());
        assertEquals("east", values.get(SIDE).orElseThrow());
        assertEquals(1, near);
        assertEquals(1, enters);
        settings.set(LINES, false);
        assertTrue(shapes().isEmpty());
        walk(513.1, 100, 400, 1);
        assertEquals("Jungle", next());
        assertEquals(1, enters);
        walk(515, 100, 400, 1);
        area("Mithril Deposits");
        walk(515, 100, 400, 12);
        assertEquals(2, enters);
        assertEquals(2, near);
        walk(530, 100, 400, 1);
        walk(515, 100, 400, 1);
        assertEquals(2, near);
        walk(532, 100, 400, 1);
        walk(515, 100, 400, 1);
        assertEquals(3, near);
    }

    @Test void floorAndRoom() {
        area("Mines of Divan");
        walk(600, 68, 400, 20);
        assertEquals("", settings.get(LEARNED));
        assertEquals("Mithril Deposits", values.get(ZONE).orElseThrow());
        assertEquals(Tone.WARNING, card().rows().getFirst().tone());
        assertEquals("4 m ↓", card().rows().getFirst().detail());
        walk(600, 63, 400, 1);
        assertEquals("Magma Fields", values.get(ZONE).orElseThrow());
        assertEquals("Mithril Deposits", next());
        assertEquals("1 m ↑", card().rows().getFirst().detail());
        settings.set(FLOOR, false);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
    }

    @Test void commissionsAndSettings() {
        walk(400, 100, 504, 1);
        job("40%");
        assertEquals("Goblin Holdout", values.get(WANTED).orElseThrow());
        assertEquals(Tone.ACCENT, card().rows().getFirst().tone());
        job("DONE");
        assertEquals(Tone.NEUTRAL, card().rows().getFirst().tone());
        settings.set(LABELS, false);
        assertEquals(14, shapes().size());
        settings.set(RANGE, 4L);
        assertTrue(shapes().isEmpty());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(LEARN, false);
        walk(514, 100, 400, 30);
        assertEquals("", settings.get(LEARNED));
        area("Mines of Divan");
        walk(514, 100, 400, 1);
        assertEquals("Jungle", next());
    }

    @Test void learnsWestSide() {
        walk(498, 100, 506, 1);
        assertFalse(hasCore());
        area("Crystal Nucleus");
        walk(500, 100, 500, 12);
        walk(500, 100, 512, 12);
        assertEquals(0, card().sides());
        area("Jungle");
        walk(498, 100, 506, 12);
        assertEquals(1, card().sides());
        assertTrue(hasCore());
        area("Crystal Nucleus");
        walk(500, 100, 506, 12);
        assertFalse(shapes().isEmpty());
        settings.set(NUCLEUS, false);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test void theNucleusBeforeTheFirstVisit() {
        walk(466, 100, 500, 1);
        assertEquals("Crystal Nucleus", next());
        assertEquals("about 7 m ←", card().rows().getFirst().detail());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Crystal Nucleus, about here")));
        game.warp("mini12B", "crystal_hollows", "Apple", "00000000-0000-0000-0000-000000000001");
        area("Jungle");
        walk(472, 100, 500, 12);
        area("Crystal Nucleus");
        walk(475, 100, 500, 12);
        area("Jungle");
        walk(472, 100, 500, 1);
        assertTrue(hasCore());
        assertEquals("1 m ←", card().rows().getFirst().detail());
    }

    private boolean hasCore() {
        return shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Crystal Nucleus"));
    }

    private List<String> zoneNames() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(Shape.Label.class::cast)
                .filter(Shape.Label::throughWalls).map(Shape.Label::text).sorted().toList();
    }

    @Test void theNucleusNamesTheZonesAroundIt() {
        area("Crystal Nucleus");
        settings.set(LINES, false);
        walk(513, 113, 513, 1);
        assertTrue(shapes().isEmpty(), "off by default");
        settings.set(NAMES, true);
        assertEquals(List.of("Goblin Holdout", "Jungle", "Mithril Deposits", "Precursor Remnants"), zoneNames());
        for (var shape : shapes()) {
            var label = (Shape.Label) shape;
            var zone = new ZoneMap().topZone(label.position().x() < 513 ? 400 : 600, label.position().z() < 513 ? 400 : 600);
            assertEquals(zone.label, label.text());
        }
        walk(477, 113, 477, 1);
        assertEquals(List.of("Goblin Holdout", "Mithril Deposits", "Precursor Remnants"), zoneNames(), "it is right here");
        game.warp("mini12B", "crystal_hollows", "Apple", "00000000-0000-0000-0000-000000000001");
        walk(513, 113, 513, 1);
        assertEquals(4, zoneNames().size());
        walk(400, 113, 400, 1);
        assertEquals(List.of(), zoneNames());
        walk(513, 50, 513, 1);
        assertEquals(List.of(), zoneNames(), "the Magma Fields lie below");
    }

    @Test void persistedShiftAndClear() {
        walk(514, 100, 400, 25);
        island("mining_3");
        disk.flush();
        silent();
        start();
        area("Mines of Divan");
        walk(514, 100, 400, 1);
        assertEquals("Mithril Deposits", next());
        settings.set(LEARNED, "");
        assertEquals("Jungle", next());
    }

    @Test void missingOutsideAndLeaving() {
        walk(508, 100, 400, 1);
        feet = null;
        game.ticks(4);
        empty();
        walk(508, 100, 900, 1);
        empty();
        walk(508, 100, 400, 1);
        assertFalse(shapes().isEmpty());
        island("mining_3");
        int before = reads;
        walk(508, 100, 400, 12);
        assertEquals(before, reads);
        empty();
    }

    private void empty() {
        assertTrue(shapes().isEmpty());
        for (var k : List.of(ZONE, NEXT, SIDE, WANTED, DISTANCE, CARD)) assertTrue(values.get(k).isEmpty());
    }
}
