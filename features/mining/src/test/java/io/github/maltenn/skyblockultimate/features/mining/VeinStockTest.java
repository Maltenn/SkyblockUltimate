package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Tunnels guides against a small world with veins that run out. */
class VeinStockTest {
    private static final String MINES = MiningTab.DWARVEN_MINES;
    private static final String UMBER = "minecraft:red_sandstone";
    private static final String ONYX = "minecraft:black_stained_glass";
    /** Three bundled Umber places, each the nearest to the one before it. */
    private static final Vec3 A = new Vec3(76.5, 118, 268.5), B = new Vec3(50.5, 116, 288.5);
    private final Map<Vec3, String> blocks = new HashMap<>();
    private ReplayHarness game;
    private Vec3 feet = A;
    private long now = 1_000_000;
    private boolean sight = true, wall;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return sight; }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.PathHit> pathHit(List<Vec3> points) {
                return wall ? Optional.of(new io.github.maltenn.skyblockultimate.api.world.PathHit(0, feet, feet)) : Optional.empty();
            }
            @Override public OptionalInt inSight(Set<String> ids, Vec3 middle, int radius, int enough) {
                return OptionalInt.of((int) blocks.entrySet().stream().filter(b -> ids.contains(b.getValue())
                        && b.getKey().distanceTo(middle) <= radius).limit(enough).count());
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, MINES, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m12B"), GameText.of("⏣ Glacite Tunnels"))));
        vein(A, UMBER, 20);
        vein(B, UMBER, 20);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void vein(Vec3 at, String block, int size) {
        for (int i = 0; i < size; i++) blocks.put(block(at, i), block);
    }

    private static Vec3 block(Vec3 at, int i) {
        return new Vec3(Math.floor(at.x()) + i % 5, at.y() + i / 5, Math.floor(at.z()) + 2);
    }

    private void commissions(String... jobs) {
        var lines = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", "Commissions:"));
        for (String job : jobs) lines.add(" " + job);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private void wait(int seconds) {
        for (int i = 0; i < seconds * 2; i++) {
            now += 500;
            game.ticks(10);
        }
    }

    /** One block every second. */
    private void mine(Vec3 at, int from, int to) {
        for (int i = from; i < to; i++) {
            String block = blocks.remove(block(at, i));
            game.kernel().events().post(new BlockMined(block, block(at, i), now));
            wait(1);
        }
    }

    private Vec3 stop() {
        return game.services().waypoints().on(MINES).stream().filter(w -> w.name().startsWith("1 "))
                .map(w -> new Vec3(w.x() + .5, w.y(), w.z() + .5)).findFirst().orElse(null);
    }

    private static final String JOB = "Umber Collector: 15%";

    @Test
    void theNextPocketComesUpBeforeThisOneIsEmpty() {
        commissions(JOB);
        assertEquals(A, stop());
        mine(A, 0, 11);
        assertEquals(A, stop(), "nine blocks left last longer than eight seconds");
        mine(A, 11, 13);
        assertEquals(B, stop(), "seven do not");
        mine(A, 13, 20);
        assertEquals(B, stop());
        commissions("Umber Collector: DONE");
        assertTrue(game.services().waypoints().on(MINES).stream().noneMatch(w -> w.name().contains("Umber")));
    }

    @Test
    void aFasterPickaxeLooksFurtherAhead() {
        commissions(JOB);
        for (int i = 0; i < 9; i++) {
            game.kernel().events().post(new BlockMined(blocks.remove(block(A, i)), block(A, i), now));
            wait(0);
            now += 500;
            game.ticks(10);
        }
        assertEquals(B, stop(), "eleven left at two a second");
    }

    @Test
    void anEmptiedPocketComesBackWithoutTurningThePlayerRound() {
        commissions(JOB);
        mine(A, 0, 20);
        feet = A.add(-12, 0, 8);
        wait(118);
        assertEquals(B, stop());
        wait(10);
        assertEquals(B, stop(), "A is back and nearer, but the player is on the way");
        blocks.values().removeIf(UMBER::equals);
        vein(A, UMBER, 20);
        feet = B;
        wait(2);
        assertNotEquals(B, stop(), "B was empty");
    }

    @Test
    void aPlaceSomebodyElseEmptiedIsLeftAtOnce() {
        blocks.keySet().removeIf(p -> p.distanceTo(A) < 12);
        feet = A.add(9, 0, 0);
        commissions(JOB);
        assertEquals(A, stop());
        wall = true;
        wait(5);
        assertEquals(A, stop(), "not in view yet");
        wall = false;
        wait(1);
        assertEquals(A, stop(), "one look is no proof");
        wait(1);
        assertNotEquals(A, stop());
        vein(A, UMBER, 10);
        wait(1);
        assertEquals(A, stop(), "seen again with ore");
    }

    /** Two materials lie side by side. The first one stays empty, and used to keep the second from being looked at. */
    @Test
    void anEmptyVeinDoesNotHideTheOneBesideIt() {
        var stock = VeinStock.READING.running(game.session().values()).orElseThrow();
        Vec3 beside = A.add(3, 0, 0);
        blocks.clear();
        commissions(JOB);
        for (int i = 0; i < 4; i++) {
            now += 500;
            stock.check("Umber", A);
            stock.check("Onyx", beside);
        }
        assertTrue(stock.out("Umber", A) && stock.out("Onyx", beside));
        vein(beside, ONYX, 20);
        wait(1);
        assertFalse(stock.out("Onyx", beside), "in full view again");
        assertTrue(stock.out("Umber", A));
    }

    @Test
    void miningAtAVeinNoListKnowsKeepsTheRouteThere() {
        Vec3 unknown = new Vec3(200.5, 118, 268.5);
        feet = unknown;
        vein(unknown, UMBER, 20);
        commissions(JOB);
        assertTrue(stop().distanceTo(unknown) > 50);
        mine(unknown, 0, 5);
        assertTrue(stop().distanceTo(unknown) < 8);
        mine(unknown, 5, 16);
        assertTrue(stop().distanceTo(unknown) > 50);
    }

    /** The nearest place in a straight line is a level up and a long walk; the second one is round the corner. */
    @Test
    void theShorterWalkWinsOverTheStraightLine() {
        var paths = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.world.WalkedPaths.class);
        paths.learn(io.github.maltenn.skyblockultimate.api.Id.of("test.paths"));
        paths.mapped(io.github.maltenn.skyblockultimate.api.Id.of("test.paths"));
        var walk = new ShortestWalk(paths);
        game.ticks(40);
        int longer = 0;
        for (var spot : TunnelSpots.ALL) {
            var others = CommissionPlaces.bundled(MINES, "Glacite Umber").stream().map(CommissionPlaces.Spot::pos).toList();
            var first = walk.of("umber", others, p -> p, spot.anchor(), null);
            assertEquals(1, first.size(), "a way is known from " + spot);
            assertEquals(first, walk.of("umber", others, p -> p, spot.anchor(), first.getFirst()), "and it stays");
            var nearest = others.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceTo(spot.anchor()))).orElseThrow();
            if (!nearest.equals(first.getFirst())) longer++;
        }
        assertTrue(longer > 5, "places where the straight line picks the longer walk: " + longer);
    }

    @Test
    void withoutSightThePlacesStayAsTheyWere() {
        sight = false;
        blocks.clear();
        commissions(JOB);
        wait(10);
        assertEquals(A, stop());
    }

    @Test
    void gemsLeadOnFromAVeinThatRunsOutAlsoWithTheRouteSwitchedOff() {
        game.kernel().settings().set(Setting.toggle("mining.commission_route.enabled", true), false);
        game.kernel().features().refresh();
        Vec3 onyx = new Vec3(5.5, 128, 308.5);
        feet = onyx;
        vein(onyx, ONYX, 20);
        game.kernel().settings().set(TunnelGems.RANGE, 256L);
        commissions("Onyx Collector: 15%");
        wait(1);
        assertTrue(game.session().values().get(TunnelGems.DISTANCE).orElseThrow() < 6);
        mine(onyx, 0, 16);
        assertTrue(game.session().values().get(TunnelGems.DISTANCE).orElseThrow() > 50);
        vein(onyx, ONYX, 20);
        wait(2);
        assertTrue(game.session().values().get(TunnelGems.DISTANCE).orElseThrow() < 8, "back in sight");
    }
}
