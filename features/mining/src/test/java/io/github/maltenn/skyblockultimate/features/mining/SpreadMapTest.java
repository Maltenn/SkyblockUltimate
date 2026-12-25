package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.SpreadMap.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpreadMapTest {
    private static final String U = "minecraft:terracotta", T = "minecraft:clay";
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<Hotm.Tree> tree;
    private TargetBlock aim;
    private Vec3 feet = pos(0);
    private Look look = new Look(0, 0);
    private long now;
    private int reads, radius;
    private boolean available = true;
    private Set<String> watched = Set.of();

    private static Vec3 pos(int x) { return new Vec3(x, 100, 0); }

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("mining.spread_map")))
                .findFirst().orElseThrow();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature)));
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
            public Optional<Look> look() { return Optional.of(look); }
            public boolean targetAvailable() { return true; }
            public Optional<TargetBlock> target() { return Optional.ofNullable(aim); }
        });
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                watched = ids;
                return () -> watched = Set.of();
            }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return available; }
            public List<VisibleBlock> near(Set<String> ids, int r) {
                reads++;
                radius = r;
                assertEquals(watched, ids);
                boolean umber = ids.contains(U);
                assertEquals(umber ? Set.of(U, "minecraft:brown_terracotta", "minecraft:red_sandstone",
                                "minecraft:smooth_red_sandstone")
                        : Set.of(T, "minecraft:cobblestone"), ids);
                return IntStream.rangeClosed(1, 8)
                        .mapToObj(i -> new VisibleBlock(umber ? U : T, pos(i), 2, i)).toList();
            }
        });
        game.showEveryCard();
        miner(1);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter("mini12B", "mining_3", "Glacite Tunnels");
    }

    private void miner(int level) {
        if (tree == null) tree = values.publish(Hotm.TREE);
        tree.set(new Hotm.Tree(Map.of("Efficient Miner",
                new HotmPerk("Efficient Miner", level, 100, HotmPerk.State.ENABLED, false, null))));
    }

    @Test
    void nothingWithoutThePerk() {
        miner(0);
        aim = new TargetBlock(T, pos(1));
        game.ticks(20);
        empty();
        assertEquals(0, reads);
        miner(1);
        game.ticks(20);
        assertFalse(shapes().isEmpty());
    }

    @Test
    void worksBeforeTheHeartOfTheMountainWasOpened() {
        tree.clear();
        aim = new TargetBlock(T, pos(1));
        game.ticks(20);
        assertFalse(shapes().isEmpty());
        tree.set(new Hotm.Tree(Map.of()));
        game.ticks(20);
        empty();
    }

    private void enter(String server, String island, String area) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server.replace("mini", "m")), GameText.of("⏣ " + area))));
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private List<Shape.Outline> shapes() {
        return game.services().worldShapes().shapes().stream().map(shape -> {
            var outline = assertInstanceOf(Shape.Outline.class, shape);
            assertFalse(outline.throughWalls());
            return outline;
        }).toList();
    }

    private void empty() {
        assertTrue(shapes().isEmpty());
        assertTrue(watched.isEmpty());
        for (var key : List.of(METAL, BEST, TARGET, AVERAGE, CARD)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void locationFilterAndMetalSwitch() {
        game.ticks(30);
        empty();
        enter("mini12B", "mining_3", "Royal Mines");
        for (String id : List.of("minecraft:cobblestone", T)) {
            aim = new TargetBlock(id, pos(1));
            game.ticks(20);
            empty();
        }
        assertEquals(0, reads);
        enter("mini13A", "mineshaft", "Mineshaft");
        game.ticks(10);
        assertEquals("Tungsten", values.get(METAL).orElseThrow());
        aim = new TargetBlock(U, pos(1));
        game.ticks(10);
        assertEquals("Umber", values.get(METAL).orElseThrow());
        settings.set(SHOW, "tungsten");
        empty();
        aim = new TargetBlock(T, pos(2));
        game.ticks(10);
        assertEquals("Tungsten", values.get(METAL).orElseThrow());
        settings.set(SHOW, "umber");
        empty();
    }

    @Test
    void cadenceLingerAndAvailability() {
        aim = new TargetBlock(U, pos(1));
        available = false;
        game.ticks(10);
        empty();
        assertEquals(0, reads);
        available = true;
        game.ticks(1);
        assertEquals(1, reads);
        game.kernel().events().post(new BlockChanged(U, "minecraft:air", pos(3), now));
        game.ticks(3);
        assertEquals(1, reads);
        game.ticks(1);
        assertEquals(2, reads);
        feet = feet.add(.9, 0, 0);
        look = new Look(4, 0);
        game.ticks(100);
        assertEquals(2, reads);
        look = new Look(5, 0);
        game.ticks(10);
        assertEquals(3, reads);
        feet = pos(1);
        game.ticks(10);
        assertEquals(4, reads);
        aim = null;
        now = 3000;
        game.ticks(1);
        assertTrue(values.get(TARGET).isEmpty());
        assertFalse(shapes().isEmpty());
        settings.set(LINGER_SECONDS, 2L);
        empty();
        aim = new TargetBlock(U, pos(1));
        game.ticks(10);
        available = false;
        game.ticks(1);
        empty();
    }

    @Test
    void presentationAndDisable() {
        aim = new TargetBlock(U, pos(3));
        game.ticks(10);
        assertEquals(6, radius);
        assertEquals(5, shapes().size());
        assertEquals(3L, values.get(TARGET).orElseThrow());
        assertEquals(8L, values.get(BEST).orElseThrow());
        assertTrue(values.get(CARD).orElseThrow().render().toString().contains("still measuring"));
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(PICK, false);
        assertEquals(4, shapes().size());
        settings.set(SHOW_REST, true);
        assertEquals(8, shapes().size());
        settings.set(MAX, 5L);
        settings.set(OPACITY, 80L);
        assertEquals(5, shapes().size());
        assertTrue(shapes().stream().allMatch(s -> s.filled() && s.argb() >>> 24 == 204));
        settings.set(COUNT, "faces");
        assertEquals(2L, values.get(TARGET).orElseThrow());
        assertEquals(2L, values.get(BEST).orElseThrow());
        settings.set(RADIUS, 8L);
        game.ticks(4);
        assertEquals(8, radius);
        settings.set(Setting.toggle("mining.spread_map.enabled", true), false);
        game.kernel().features().refresh();
        empty();
    }

    @Test
    void breakStartsMapAndMeasuresOnlySameMetalOnThisServer() {
        for (int i = 0; i < 5; i++) {
            game.kernel().events().post(new BlockBroken(T, pos(1), now));
            for (String id : List.of(T, "minecraft:cobblestone", U)) {
                game.kernel().events().post(new BlockChanged(id, "minecraft:air",
                        pos(id.equals(T) ? 1 : id.equals(U) ? 3 : 2), now + 100));
            }
            now += 1100;
            game.ticks(6);
            if (i < 4) assertTrue(values.get(AVERAGE).isEmpty());
        }
        assertEquals(100L, values.get(AVERAGE).orElseThrow());
        assertEquals("Tungsten", values.get(METAL).orElseThrow());
        enter("mini99B", "mining_3", "Glacite Tunnels");
        aim = new TargetBlock(T, pos(1));
        game.ticks(10);
        assertTrue(values.get(AVERAGE).isEmpty());
        assertTrue(values.get(METAL).isPresent());
    }

    /** The server clears the spread blocks first, then the player's own. */
    @Test
    void serverBreaksMeasureTheSpreadThatCameFirst() {
        for (int i = 0; i < 5; i++) {
            aim = new TargetBlock(T, pos(1));
            game.ticks(2);
            ServerMining.gone(game, T, pos(2), now);
            ServerMining.own(game, T, pos(1), now + 50);
            now += 1100;
            game.ticks(6);
        }
        assertEquals(100L, values.get(AVERAGE).orElseThrow());
    }

    @Test
    void anotherPlayersBlocksMeasureNothing() {
        for (int i = 0; i < 6; i++) {
            aim = new TargetBlock(T, pos(1));
            game.ticks(2);
            ServerMining.gone(game, T, pos(2), now);
            now += 1100;
            game.ticks(6);
        }
        assertTrue(values.get(AVERAGE).isEmpty());
    }
}
