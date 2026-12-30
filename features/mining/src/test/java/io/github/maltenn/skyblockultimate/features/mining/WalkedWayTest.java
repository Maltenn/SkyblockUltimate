package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.AskedLine;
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
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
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
        now += 2_500;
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
        assertEquals(io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground.MAPPED, lines.get(1).ground(), "nobody walked it " + lines);
        tab("Lava Springs Mithril: DONE");
        settings.set(CommissionRoute.HAND_IN, false);
        game.ticks(10);
        assertEquals(List.of(), lines());
    }

    /** At a bundled Onyx place, 125 blocks from the next, on a first visit. */
    @Test
    void bundledGemsHaveOneLine() {
        var paths = game.kernel().services().get(WalkedPaths.class);
        var mapped = paths.mapped(Id.of("test.paths"));
        paths.forget();
        area("Glacite Tunnels");
        player.teleport(5.5, 128, 308.5);
        game.ticks(20);
        assertEquals(List.of(), lines(), "nobody asked for it");
        tab("Peridot Gemstone Collector: 10%");
        game.ticks(20);
        assertLine(ROUTE, "the commission route");
        // No way is known any more: the bundled place does not count, a vein the player saw does.
        mapped.close();
        now += 2_500;
        game.ticks(20);
        assertEquals(List.of(), lines());
        player.walk(45.5, 308.5);
        game.kernel().events().post(new BlockBroken("minecraft:green_stained_glass", new Vec3(48, 128, 308), 0));
        player.teleport(5.5, 128, 308.5);
        game.ticks(20);
        assertFalse(lines().isEmpty());
        assertEquals(TunnelGems.rgb(Gem.Type.PERIDOT), lines().getFirst().argb() & 0xffffff);
    }

    private static final int ROUTE = 0x7fb2ff;
    private static final int AMBER = TunnelGems.rgb(Gem.Type.AMBER);

    private void assertLine(int color, String why) {
        assertEquals(1, ends(), why);
        for (var line : lines()) assertEquals(color, line.argb() & 0xffffff, why);
    }

    /** Tick by tick, as the player sees it. */
    private void onlyAmber(int ticks) {
        for (int i = 0; i < ticks; i++) {
            now += 50;
            game.ticks(1);
            for (var line : lines()) assertEquals(AMBER, line.argb() & 0xffffff);
            assertTrue(ends() <= 1);
        }
    }

    @Test
    void theChosenGemHasTheLineBeforeTheCommissionRoute() {
        var paths = game.kernel().services().get(WalkedPaths.class);
        var mapped = paths.mapped(Id.of("test.paths"));
        paths.forget();
        area("Glacite Tunnels");
        player.teleport(5.5, 128, 308.5);
        tab("Peridot Gemstone Collector: 10%", "Royal Mines Titanium: 10%");
        game.ticks(20);
        assertLine(ROUTE, "no gem chosen");
        var before = lines();
        var marks = game.services().waypoints().on(MINES);
        settings.set(TunnelGems.GEM, "amber");
        assertLine(AMBER, "at once");
        assertEquals(marks, game.services().waypoints().on(MINES), "the route keeps its marks");
        assertEquals("Amber", game.session().values().get(TunnelGems.CARD).orElseThrow().rows().getFirst().name());
        onlyAmber(20);
        settings.set(TunnelGems.GEM, "none");
        assertEquals(before, lines(), "as before, at once");
        settings.set(TunnelGems.GEM, "amber");
        // To the place along the line, and a stay there: the route does not come in between.
        for (int i = 0; i < 80 && !lines().isEmpty(); i++) {
            var step = lines().getFirst().to();
            player.teleport(step.x(), step.y() - .6, step.z());
            onlyAmber(10);
        }
        assertEquals(List.of(), lines(), "arrived");
        onlyAmber(100);
        for (int i = 0; i < 5; i++) {
            Vec3 feet = player.feet();
            game.kernel().events().post(new BlockBroken("minecraft:orange_stained_glass",
                    new Vec3(Math.floor(feet.x()), Math.floor(feet.y()) + i, Math.floor(feet.z())), now));
        }
        onlyAmber(20);
        player.teleport(5.5, 128, 308.5);
        onlyAmber(20);
        assertLine(AMBER, "on to the next");
        settings.set(TunnelGems.MARKERS, false);
        assertLine(ROUTE, "marks off");
        settings.set(TunnelGems.MARKERS, true);
        assertLine(AMBER, "marks on");
        area("Dwarven Base Camp");
        assertLine(ROUTE, "outside the Tunnels");
        area("Glacite Tunnels");
        assertLine(AMBER, "back");
        var enabled = Setting.toggle("mining.tunnel_gems.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        game.ticks(1);
        assertLine(ROUTE, "Gem veins off");
        settings.set(enabled, true);
        game.kernel().features().refresh();
        game.ticks(20);
        assertLine(AMBER, "on");
        game.warp("mini77C", MINES, "Apple", "11111111-2222-3333-4444-555555555555");
        area("Glacite Tunnels");
        tab("Peridot Gemstone Collector: 10%", "Royal Mines Titanium: 10%");
        game.ticks(20);
        assertLine(AMBER, "after a warp");
        settings.set(TunnelGems.GEM, "none");
        assertLine(ROUTE, "reset");
        mapped.close();
    }

    @Test
    void withoutAWayToTheChosenGemTheRouteLeads() {
        area("Glacite Tunnels");
        game.services().waypoints().put(MINES, new Waypoint("Lava Springs", 40, 100, 45, -1));
        player.teleport(.5, 100, .5);
        tab("Lava Springs Mithril: 42%");
        game.ticks(10);
        assertWay();
        var before = lines();
        settings.set(TunnelGems.GEM, "amber");
        for (int i = 0; i < 60; i++) {
            now += 50;
            game.ticks(1);
            assertEquals(before, lines());
        }
    }

    /** Every line ends in one faint stretch to its target. */
    private long ends() {
        return lines().stream().filter(l -> l.argb() >>> 24 == 0x55).count();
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

    /** On a first visit to the Tunnels, with every question for a way counted. */
    private AskedWays firstVisit() {
        var asked = new AskedWays(game);
        var paths = game.kernel().services().get(WalkedPaths.class);
        paths.mapped(Id.of("test.paths"));
        game.warp("mini77C", MINES, "Apple", "11111111-2222-3333-4444-555555555555");
        paths.forget();
        area("Glacite Tunnels");
        player.teleport(5.5, 128, 308.5);
        return asked;
    }

    @Test
    void theRouteWaitsForALineAskedFor() {
        var asked = firstVisit();
        var guide = new AskedLine(game);
        guide.set(true);
        tab("Peridot Gemstone Collector: 10%", "Royal Mines Titanium: 10%");
        int none = asked.count;
        game.ticks(20);
        assertEquals(List.of(), lines(), "set before the first job");
        assertEquals(none, asked.count, "no way that is not drawn");
        assertEquals(2, game.services().waypoints().on(MINES).size());
        guide.set(false);
        assertLine(ROUTE, "at once");
        // Measured by the walk now, which may name another vein than the straight line did.
        var marks = game.services().waypoints().on(MINES);
        game.ticks(20);
        assertLine(ROUTE, "one line");
        var before = lines();
        var shapes = game.services().worldShapes().shapes().stream().filter(s -> !(s instanceof Shape.Line)).toList();
        guide.set(true);
        assertEquals(List.of(), lines(), "at once");
        int count = asked.count;
        game.ticks(40);
        assertEquals(List.of(), lines());
        assertEquals(count, asked.count);
        assertEquals(marks, game.services().waypoints().on(MINES), "the marks stay");
        assertEquals(shapes, game.services().worldShapes().shapes());
        assertEquals(2L, game.session().values().get(CommissionRoute.STOPS).orElseThrow());
        guide.set(false);
        assertEquals(before, lines(), "as before, at once");

        // Handed in meanwhile.
        guide.set(true);
        tab();
        guide.set(false);
        game.ticks(10);
        assertEquals(List.of(), lines());
        tab("Peridot Gemstone Collector: 20%");
        game.ticks(10);
        assertLine(ROUTE, "a new job");
        guide.set(true);
        game.warp("mini78C", MINES, "Apple", "11111111-2222-3333-4444-555555555555");
        area("Glacite Tunnels");
        tab("Peridot Gemstone Collector: 20%");
        game.ticks(20);
        assertEquals(List.of(), lines());
        guide.close();
        assertLine(ROUTE, "after a warp");
    }

    @Test
    void theChosenGemWaitsForALineAskedForAndIsBackBeforeTheRoute() {
        var asked = firstVisit();
        var values = game.session().values();
        tab("Peridot Gemstone Collector: 10%", "Royal Mines Titanium: 10%");
        settings.set(TunnelGems.GEM, "amber");
        game.ticks(20);
        assertLine(AMBER, "chosen");
        var before = lines();
        var card = values.get(TunnelGems.CARD);
        var guide = new AskedLine(game);
        guide.set(true);
        assertEquals(List.of(), lines(), "at once");
        assertEquals(card, values.get(TunnelGems.CARD));
        int count = asked.count;
        for (int i = 0; i < 100; i++) {
            now += 50;
            game.ticks(1);
            assertEquals(List.of(), lines());
        }
        assertEquals(count, asked.count, "no way that is not drawn");
        guide.set(false);
        assertEquals(before, lines(), "as before, at once");
        onlyAmber(60);

        // Past the place and back: without the pause it would come last now.
        long away = values.get(TunnelGems.DISTANCE).orElseThrow();
        var end = lines().getLast().to();
        Vec3 from = player.feet();
        guide.set(true);
        player.teleport(end.x(), end.y(), end.z());
        game.ticks(20);
        assertTrue(values.get(TunnelGems.DISTANCE).orElseThrow() <= 6);
        player.teleport(from.x(), from.y(), from.z());
        game.ticks(20);
        assertEquals(away, values.get(TunnelGems.DISTANCE).orElseThrow());
        guide.set(false);
        assertEquals(before, lines());

        // Given up meanwhile, and chosen meanwhile.
        guide.set(true);
        settings.set(TunnelGems.GEM, "none");
        guide.set(false);
        assertLine(ROUTE, "the route is next");
        guide.set(true);
        settings.set(TunnelGems.GEM, "amber");
        guide.set(false);
        assertLine(AMBER, "chosen while waiting");
        guide.set(true);
        area("Dwarven Base Camp");
        guide.set(false);
        assertLine(ROUTE, "outside the Tunnels");
        guide.set(true);
        game.warp("mini78C", MINES, "Apple", "11111111-2222-3333-4444-555555555555");
        area("Glacite Tunnels");
        tab("Royal Mines Titanium: 10%");
        game.ticks(20);
        assertEquals(List.of(), lines());
        guide.close();
        assertLine(AMBER, "after a warp");
    }

    @Test
    void theVeinOfACommissionWaitsForALineAskedFor() {
        area("Glacite Tunnels");
        game.kernel().events().post(new BlockBroken("minecraft:black_stained_glass", new Vec3(40, 100, 43), 0));
        player.teleport(.5, 100, .5);
        tab("Onyx Gemstone Collector: 10%");
        game.ticks(10);
        assertWay();
        var guide = new AskedLine(game);
        guide.set(true);
        game.ticks(20);
        assertEquals(List.of(), lines());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(Shape.Outline.class::isInstance));
        guide.set(false);
        assertWay();
    }
}
