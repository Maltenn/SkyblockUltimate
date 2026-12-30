package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Monoliths.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class MonolithsTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final Vec3 p = new Vec3(1, 2, 3);
    private boolean egg, unavailable, hidden;
    private int reads, cubes;
    private final List<String> notices = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(1000),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().equals(Id.of(ID))).toList()));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Monoliths.MARK, "both");
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setOutput(new io.github.maltenn.skyblockultimate.core.alert.ClientOutput() {
            public void notice(String text) { notices.add(text); }
            public void chat(String text) { fail(text); }
            // The way of that notice into chat, since small notices are off by default.
            public void news(io.github.maltenn.skyblockultimate.core.alert.ChatLine line) { }
            public void sound(io.github.maltenn.skyblockultimate.api.alert.Alerts.Sound sound) { fail(sound.name()); }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(p); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return !unavailable; }
            public List<VisibleBlock> near(Set<String> ids, int radius) {
                assertEquals(Set.of(MonolithHunt.EGG), ids);
                assertEquals(8, radius);
                reads++;
                return egg && !hidden ? List.of(new VisibleBlock(MonolithHunt.EGG, p, 1, 0)) : List.of();
            }
            public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
                cubes++;
                assertEquals(2, low);
                assertEquals(2, high);
                return Optional.of(new BlockCube(corner, List.of(new TargetBlock("stone", corner.add(0,-1,0)))));
            }
        });
        for (String key : List.of("_learned", "_seen", "_found"))
            game.services().triggers().listen(Id.of(ID + key), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter("mini12B", "mining_3", "Royal Mines");
    }

    private void enter(String server, String mode, String area) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server.replace("mini", "m")), GameText.of("⏣ " + area))));
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    private long notices() {
        return notices.size();
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test void firstSightPerServer() {
        game.ticks(10);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(shapes().isEmpty());
        assertEquals(0, notices());
        assertEquals(0, cubes);
        egg = true;
        game.ticks(10);
        assertTrue(values.get(VISIBLE).orElseThrow());
        assertEquals(1, notices());
        assertEquals("Dark Monolith · Royal Mines", notices.getFirst());
        game.ticks(20);
        assertEquals(1, notices());
        assertEquals(2, events.size());
        assertEquals("Royal Mines", events.getLast().get("place"));
        assertFalse(assertInstanceOf(Shape.Outline.class, shapes().getFirst()).throughWalls());
        enter("mini22A", "hub", "Village");
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        enter("mini12B", "mining_3", "Royal Mines");
        game.ticks(10);
        assertEquals(1, notices());
        assertFalse(values.get(HUNTING).orElseThrow(), "walking past one is no hunt");
        assertEquals(new Card("Dark Monolith", 0, 0, 0, 0, 0, 0), values.get(CARD).orElseThrow());
        assertEquals(1, shapes().size());
        enter("mini13B", "mining_3", "Royal Mines");
        game.ticks(10);
        assertEquals(2, notices());
        assertEquals(15L, values.get(SPOTS).orElseThrow());
        settings.set(Setting.toggle(ID + ".enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(VISIBLE).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test void excluded() {
        egg = true;
        enter("mini12B", "mining_3", "Glacite Tunnels");
        game.ticks(20);
        enter("mini22A", "hub", "Village");
        game.ticks(20);
        assertEquals(0, reads);
        assertEquals(0, notices());
        assertTrue(events.isEmpty());
    }

    private List<?> snapshot() {
        return List.of(values.get(CARD), values.get(NEXT), values.get(DISTANCE), values.get(CHECKED),
                values.get(VISIBLE), values.get(HUNTING), values.get(SPOTS), values.get(FOUND),
                values.get(TOTAL), values.get(COINS), values.get(POWDER), values.get(AVAILABLE),
                List.copyOf(shapes()), List.copyOf(events), notices());
    }

    @Test void hiddenAndBudget() {
        settings.set(LEARNED, "A|1|2|3;B|10|2|3");
        settings.set(SHOW, "always");
        settings.set(MAX, 2L);
        unavailable = true;
        game.ticks(20);
        assertEquals(0L, values.get(CHECKED).orElseThrow());
        assertEquals(0, cubes);
        assertEquals(4, shapes().size());
        unavailable = false;
        game.ticks(20);
        assertEquals(1L, values.get(CHECKED).orElseThrow());
        assertTrue(values.get(CARD).isPresent());
        var empty = snapshot();
        hidden = egg = true;
        game.ticks(100);
        assertEquals(empty, snapshot());
        assertEquals(12, cubes);
        assertEquals(12, reads);
    }

    @Test void waypointAndRotation() {
        settings.set(LEARNED, "A|1|2|3;B|10|2|3;C|20|2|3");
        game.services().waypoints().put("mining_3", new Waypoint("Home", 1, 2, 3, 0xffffffff));
        settings.set(MAX, 1L);
        settings.set(SHOW, "always");
        assertEquals(2, shapes().size());
        assertEquals("Check B", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        game.ticks(10);
        assertEquals(1L, values.get(CHECKED).orElseThrow());
        enter("mini13B", "mining_3", "Royal Mines");
        assertEquals(0L, values.get(CHECKED).orElseThrow());
    }

    @Test void breakNeedsReward() {
        game.kernel().events().post(new BlockBroken(MonolithHunt.EGG, p, 500));
        assertTrue(settings.get(LEARNED).isEmpty());
        game.accept(new Facts.Chat(GameText.of(MonolithPatterns.FOUND.examples().getFirst()), false));
        assertEquals("Royal Mines|1|2|3", settings.get(LEARNED));
        assertEquals(50000L, values.get(COINS).orElseThrow());
        assertTrue(values.get(POWDER).isEmpty());
        // Taking one starts the hunt: the nearest places to look at, none of them shown as an egg.
        assertTrue(values.get(HUNTING).orElseThrow());
        assertEquals(6, shapes().size());
        assertTrue(shapes().stream().filter(Shape.Label.class::isInstance)
                .allMatch(s -> ((Shape.Label) s).text().startsWith("Check ")));
    }

    @Test void collectionAndTotals() {
        game.kernel().events().post(new BlockUsed(MonolithHunt.EGG, p, 500));
        assertTrue(settings.get(LEARNED).isEmpty());
        game.accept(new Facts.Chat(GameText.of(MonolithPatterns.FOUND.examples().get(1)), false));
        assertEquals(2500L, values.get(COINS).orElseThrow());
        assertEquals(1000L, values.get(POWDER).orElseThrow());
        assertEquals("Royal Mines", events.getLast().get("place"));
        assertEquals(1L, values.get(FOUND).orElseThrow());
        game.accept(new Facts.Chat(GameText.of(MonolithPatterns.PREFIX + "unknown reward!"), false));
        assertEquals("unknown reward", events.getLast().get("other"));
        assertEquals(2L, values.get(TOTAL).orElseThrow());
    }

    @Test void onlySightReads() throws Exception {
        Path folder = Path.of("src/main/java", getClass().getPackageName().replace('.', '/'));
        try (var paths = Files.newDirectoryStream(folder, "Monolith*.java")) {
            for (Path file : paths)
                for (String forbidden : List.of("BlockChanges", "watchBlocks", "watchArea", "watchColumn"))
                    assertFalse(Files.readString(file).contains(forbidden), file.toString());
        }
    }

    @Test void anEggTheServerTakesAwayIsLearnedOnlyWhenDug() {
        ServerMining.gone(game, MonolithHunt.EGG, p, 500);
        game.accept(new Facts.Chat(GameText.of(MonolithPatterns.FOUND.examples().getFirst()), false));
        assertTrue(settings.get(LEARNED).isEmpty());
        ServerMining.own(game, MonolithHunt.EGG, p, 500);
        game.accept(new Facts.Chat(GameText.of(MonolithPatterns.FOUND.examples().getFirst()), false));
        assertEquals("Royal Mines|1|2|3", settings.get(LEARNED));
    }
}
