package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.testkit.Walker;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The commission route and the gem veins lead over walked ground. */
class WalkedWayTest {
    private static final String MINES = MiningTab.DWARVEN_MINES;
    private ReplayHarness game;
    private Settings settings;
    private Walker player;
    private Subscription learning;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        player = new Walker(game, new Vec3(.5, 100, .5));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(player.feet()); }
        });
        learning = game.kernel().services().get(WalkedPaths.class).learn(Id.of("test.paths"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, MINES, null));
        player.teleport(.5, 100, .5).walk(40.5, .5).walk(40.5, 40.5);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m12B"), GameText.of("⏣ " + name))));
    }

    private void tab(String... jobs) {
        var lines = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", "Commissions:"));
        for (String job : jobs) lines.add(" " + job);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private List<Shape.Line> lines() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Line.class::isInstance)
                .map(Shape.Line.class::cast).toList();
    }

    private void assertWay() {
        var lines = lines();
        assertTrue(lines.size() > 20, "" + lines);
        assertTrue(lines.stream().noneMatch(Shape.Line::throughWalls));
        assertTrue(lines.stream().noneMatch(l -> l.from().x() < 38 && l.to().z() > 3), "" + lines);
        assertEquals(0x55, lines.getLast().argb() >>> 24);
    }

    @Test
    void commissionRouteLeadsToItsFirstStop() {
        game.services().waypoints().put(MINES, new Waypoint("Lava Springs", 40, 100, 45, -1));
        game.services().waypoints().put(MINES, new Waypoint("Royal Mines", 400, 100, 45, -1));
        player.teleport(.5, 100, .5);
        tab("Lava Springs Mithril: 42%", "Royal Mines Titanium: 10%");
        game.ticks(10);
        assertWay();
        var before = lines();
        game.ticks(40);
        assertEquals(before, lines());
        settings.set(CommissionRoute.MARKERS, false);
        assertEquals(List.of(), lines());
        settings.set(CommissionRoute.MARKERS, true);
        player.walk(40.5, .5).walk(40.5, 36);
        game.ticks(10);
        assertEquals(List.of(), lines(), "arrived");
        player.teleport(.5, 100, .5);
        game.ticks(10);
        assertWay();
        learning.close();
        game.ticks(10);
        assertEquals(List.of(), lines(), "no straight line where there was none before");
        tab();
        game.ticks(10);
        assertEquals(List.of(), lines());
    }

    /** A new player at /warp mines, who never walked here. */
    @Test
    void onTheFirstVisitOnlyACommissionBringsALine() {
        var paths = game.kernel().services().get(WalkedPaths.class);
        paths.mapped(Id.of("test.paths"));
        paths.forget();
        player.teleport(-48.5, 200, -121.5);
        game.ticks(20);
        assertEquals(List.of(), lines(), "no job, no line");
        tab("Lava Springs Mithril: 42%", "Royal Mines Titanium: 10%");
        game.ticks(10);
        var lines = lines();
        assertTrue(lines.size() > 5 && lines.size() <= 48, "one way at most " + lines.size());
        assertTrue(lines.stream().noneMatch(Shape.Line::throughWalls));
        assertTrue(lines.get(1).from().distanceTo(lines.get(0).to()) > .3, "dashed " + lines);
        tab("Lava Springs Mithril: DONE");
        settings.set(CommissionRoute.HAND_IN, false);
        game.ticks(10);
        assertEquals(List.of(), lines());
    }

    @Test
    void gemVeinsLeadOnlyToAWantedOneAndNeverBesideTheRoute() {
        area("Glacite Tunnels");
        var vein = new Vec3(40, 100, 43);
        game.kernel().events().post(new BlockBroken("minecraft:black_stained_glass", vein, 0));
        player.teleport(.5, 100, .5);
        game.ticks(10);
        assertEquals(List.of(), lines(), "nobody asked for it");
        tab("Onyx Gemstone Collector: 10%");
        game.ticks(10);
        assertWay();
        settings.set(TunnelGems.THROUGH_WALLS, true);
        assertTrue(lines().getLast().throughWalls(), "the unknown part follows the setting at once");
        settings.set(TunnelGems.THROUGH_WALLS, false);
        assertWay();
        // A stop nearer than the bundled Onyx veins: the route leads now, so there is one line, not two.
        game.services().waypoints().put(MINES, new Waypoint("Royal Mines", 200, 100, 45, -1));
        tab("Onyx Gemstone Collector: 10%", "Royal Mines Titanium: 10%");
        game.ticks(20);
        assertEquals(List.of(), lines());
    }
}
