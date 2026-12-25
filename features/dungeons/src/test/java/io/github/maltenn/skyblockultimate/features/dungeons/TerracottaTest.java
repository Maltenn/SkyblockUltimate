package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Terracotta.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TerracottaTest {
    private static final String START = "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!";
    private static final String END = "[BOSS] Sadan: ENOUGH!";
    private static final String DONE = " ☠ Defeated Sadan in 03m 12s";
    private static final String AIR = "minecraft:air", POT = "minecraft:flower_pot";
    private final Set<String> watched = new HashSet<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private boolean available = true;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = Set.of(Id.of("dungeons.terracotta"), Id.of("dungeons.splits"));
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> ids.contains(f.id())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return available; }
            public Subscription watch(Set<String> ids) {
                assertTrue(watched.isEmpty());
                watched.addAll(ids);
                return watched::clear;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "dungeon");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(watched.isEmpty());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"))));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void advance(long millis) {
        now += millis;
        game.ticks(1);
    }

    private void block(int x, String from, String to) {
        game.kernel().events().post(new BlockChanged(from, to, new Vec3(x, 70, 4), now));
    }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon." + name), events::add);
        return events;
    }

    private void absent() {
        for (var key : List.of(SECONDS, LEFT, WAITING, NEXT)) assertTrue(values.get(key).isEmpty());
        assertTrue(watched.isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void cardContains(String... texts) {
        String card = content(values).toString();
        for (String text : texts) assertTrue(card.contains(text), text);
    }

    @Test
    void normalPhase() {
        var starts = listen("terracotta_start");
        var respawns = listen("terracotta_respawn");
        var ends = listen("terracotta_end");
        floor("F6");
        block(0, AIR, POT);
        chat("[BOSS] Bonzo: Gratz for making it this far...");
        absent();
        chat(START);
        assertEquals(TerracottaPots.IDS, watched);
        assertEquals(0L, values.get(WAITING).orElseThrow());
        block(1, AIR, POT);
        advance(1000);
        chat(START);
        assertEquals(List.of(Map.of("floor", "F6")), starts);
        block(1, AIR, POT);
        block(2, AIR, "minecraft:potted_poppy");
        assertEquals(2L, values.get(WAITING).orElseThrow());
        assertEquals(14.0, values.get(NEXT).orElseThrow());
        cardContains("Terracotta", "0:01", "Still to come back", "Back in", "~14.0s");
        var shapes = game.services().worldShapes().shapes();
        assertEquals(new Shape.Label(new Vec3(1.5, 71, 4.5), "~14.0s", 0xFF61E493, false, false), shapes.getFirst());
        advance(9000);
        assertEquals(0xFFFFBA48, ((Shape.Label) game.services().worldShapes().shapes().getFirst()).argb());
        advance(3000);
        assertEquals(0xFFFF565D, ((Shape.Label) game.services().worldShapes().shapes().getFirst()).argb());
        assertTrue(game.alerts().isEmpty());
        advance(2000);
        assertEquals(List.of(Map.of("waiting", 1L)), respawns);
        assertEquals(15L, values.get(SECONDS).orElseThrow());
        chat(END);
        chat(END);
        absent();
        assertEquals(List.of(Map.of("floor", "F6", "seconds", 15L, "ticks", 300L,
                "respawns", 1L, "source", "client")), ends);
        game.ticks(59);
        cardContains("0:15");
        game.ticks(1);
        assertSame(Element.EMPTY, content(values));
    }

    @Test
    void masterAndLiveSettings() {
        floor("M6");
        chat(START);
        block(1, AIR, POT);
        assertEquals(12.0, values.get(NEXT).orElseThrow());
        advance(1000);
        block(2, AIR, POT);
        settings.set(MAX_LABELS, 1L);
        assertEquals(1, game.services().worldShapes().shapes().size());
        assertEquals(new Vec3(1.5, 71, 4.5), ((Shape.Label) game.services().worldShapes().shapes().getFirst()).position());
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        settings.set(LABELS, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(HUD, true);
        settings.set(LABELS, true);
        settings.set(M6_TICKS, 60L);
        cardContains("~2.0s");
        settings.set(NEXT_SOUND, true);
        advance(100);
        assertEquals(List.of("sound PING"), game.alerts());
        block(1, POT, AIR);
        assertEquals(1L, values.get(WAITING).orElseThrow());
        assertEquals(1, game.services().worldShapes().shapes().size());
        settings.set(Setting.toggle("dungeons.terracotta.enabled", true), false);
        game.kernel().features().refresh();
        absent();
    }

    @Test
    void learnsOnlyCompletedRunsAndFallsBackToElapsed() {
        floor("F6");
        for (int i = 0; i < 2; i++) {
            chat(START);
            assertTrue(values.get(LEFT).isEmpty());
            advance(30000);
            chat(END);
        }
        chat(START);
        advance(3000);
        assertEquals(27L, values.get(LEFT).orElseThrow());
        cardContains("~0:27 left");
        settings.set(ESTIMATE, false);
        assertTrue(values.get(LEFT).isEmpty());
        cardContains("0:03");
        settings.set(ESTIMATE, true);
        cardContains("~0:27 left");
        advance(28000);
        assertTrue(values.get(LEFT).isEmpty());
        cardContains("0:31");
        chat(DONE);
    }

    @Test
    void scopeAndSilentResets() {
        var ends = listen("terracotta_end");
        floor("F7");
        chat(START);
        absent();
        floor("F6");
        for (Runnable reset : List.<Runnable>of(() -> chat(DONE),
                () -> game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                        List.of(GameText.of("12/14/26 m77CK"), GameText.of("The Catacombs (F6)")))),
                () -> game.kernel().events().post(new ConnectionSample(now, 1000, null, null, null,
                        null, null, null, null, List.of(), null, 0, true)),
                () -> chat("Profile ID: 12345678-1234-1234-1234-123456789abc"), () -> location("mini3", "hub"))) {
            chat(START);
            block(1, AIR, POT);
            assertEquals(1L, values.get(WAITING).orElseThrow());
            reset.run();
            absent();
            assertSame(Element.EMPTY, content(values));
        }
        chat(START);
        absent();
        assertTrue(ends.isEmpty());
    }

    @Test
    void slowServerAndProjectionShareThePhaseAnchor() {
        floor("F6");
        var ends = listen("terracotta_end");
        // One world sample allows projection. A second establishes the measured rate.
        network(1000, 40);
        chat(START);
        block(1, AIR, POT);
        advance(500);
        cardContains("~14.5s");
        network(2000, 50);
        assertEquals(14.5, values.get(NEXT).orElseThrow());
        assertEquals("14.5s", ((Shape.Label) game.services().worldShapes().shapes().getFirst()).text());
        network(3000, 60);
        chat(END);
        assertEquals(20L, ends.getFirst().get("ticks"));
        assertEquals("server", ends.getFirst().get("source"));
    }

    private void network(long millis, long world) {
        now = millis;
        long at = now + 500000;
        game.accept(new Facts.Network(at, 1000, null, null, null, null, null, world, at, List.of(), null, 0));
        game.ticks(1);
    }

    @Test
    void unknownFloorAndUnavailableBlocks() {
        available = false;
        chat(START);
        advance(1200);
        cardContains("0:01", "Cannot tell when they come back");
        assertTrue(watched.isEmpty());
        available = true;
        advance(50);
        block(1, AIR, POT);
        assertEquals(15.0, values.get(NEXT).orElseThrow());
        settings.set(F6_TICKS, 100L);
        assertEquals(5.0, values.get(NEXT).orElseThrow());
        available = false;
        advance(50);
        cardContains("Cannot tell when they come back");
        chat(DONE);
    }

    @Test
    void sharesCuesWithSplits() {
        floor("F6");
        var splits = listen("split");
        chat("[NPC] Mort: Here, I found this map when I first entered the dungeon.");
        advance(1000);
        chat(START);
        advance(5000);
        chat(END);
        assertEquals("Terracottas", splits.getLast().get("name"));
        assertEquals(5.0, splits.getLast().get("segment"));
        absent();
    }
}
