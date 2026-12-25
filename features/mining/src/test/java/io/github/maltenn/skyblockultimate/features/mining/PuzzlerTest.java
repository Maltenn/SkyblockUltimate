package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PuzzlerTest {
    private static final String ARROWS = "◀▲◀▲▲▶▶◀▲▼";
    private static final String CLUE = "[NPC] Puzzler: " + ARROWS;
    @TempDir Path folder;
    private long now = 1000;
    private ReplayHarness game;
    private Values values;
    private Vec3 feet;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return feet != null; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.DWARVEN_MINES);
        server("m1A");
    }

    @AfterEach
    void check() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, mode, null));
    }

    private void server(String id) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + id))));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private List<Map<String, Object>> listen(String event) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining.puzzler_" + event), seen::add);
        return seen;
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void cleared() {
        assertTrue(shapes().isEmpty());
        assertTrue(game.services().waypoints().on(MiningTab.DWARVEN_MINES).isEmpty());
        assertFalse(values.get(Puzzler.ACTIVE).orElseThrow());
        for (var key : List.of(Puzzler.X, Puzzler.Y, Puzzler.Z, Puzzler.OFFSET, Puzzler.ARROWS, Puzzler.DISTANCE)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void clue() {
        var clues = listen("clue");
        chat(CLUE);
        assertEquals(182L, values.get(Puzzler.X).orElseThrow());
        assertEquals(195L, values.get(Puzzler.Y).orElseThrow());
        assertEquals(138L, values.get(Puzzler.Z).orElseThrow());
        assertEquals(ARROWS, values.get(Puzzler.ARROWS).orElseThrow());
        assertEquals("1 east, 3 south", values.get(Puzzler.OFFSET).orElseThrow());
        assertTrue(values.get(Puzzler.ACTIVE).orElseThrow());
        assertEquals(List.of("chat [SBU] Puzzler: mine 182, 195, 138 · 1 east, 3 south"), game.alerts());
        assertEquals(List.of(Map.of("arrows", ARROWS, "x", 182L, "y", 195L, "z", 138L,
                "east", 1L, "south", 3L)), clues);
        assertEquals(List.of(new Shape.Outline(Box.block(182, 195, 138), 0xff55aaff, true, true),
                new Shape.Label(new Vec3(182.5, 197, 138.5), "Puzzler", 0xff55aaff, true, true)), shapes());
    }

    @Test
    void settingsRedrawImmediately() {
        var settings = game.kernel().settings();
        settings.set(Puzzler.CHAT, false);
        chat(CLUE);
        assertTrue(game.alerts().isEmpty());
        settings.set(Puzzler.BEAM, true);
        assertTrue(shapes().stream().anyMatch(Shape.Beam.class::isInstance));
        settings.set(Puzzler.PATH, true);
        assertEquals(10, shapes().stream().filter(Shape.Line.class::isInstance).count());
        assertTrue(shapes().contains(new Shape.Line(new Vec3(181.5, 196.02, 135.5),
                new Vec3(182.5, 196.02, 135.5), 0xff55aaff, false)));
        settings.set(Puzzler.BEAM, false);
        settings.set(Puzzler.PATH, false);
        assertEquals(1, game.services().waypoints().on(MiningTab.DWARVEN_MINES).size());
        settings.set(Puzzler.WAYPOINT, false);
        assertTrue(game.services().waypoints().on(MiningTab.DWARVEN_MINES).isEmpty());
        assertEquals(1, shapes().size());
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
    }

    @Test
    void cancellingPathOnlyOutlinesStart() {
        game.kernel().settings().set(Puzzler.PATH, true);
        game.kernel().settings().set(Puzzler.BEAM, true);
        chat("[NPC] Puzzler: " + "▲▼".repeat(5));
        assertEquals(List.of(new Shape.Outline(Box.block(181, 195, 135), 0xff55aaff, true, true)), shapes());
    }

    @Test
    void repeatOnlyRefreshesTimeout() {
        var clues = listen("clue");
        chat(CLUE);
        now += 500_000;
        chat(CLUE);
        now += 200_000;
        game.ticks(20);
        assertTrue(values.get(Puzzler.ACTIVE).orElseThrow());
        assertEquals(1, game.alerts().size());
        assertEquals(1, clues.size());
    }

    @Test
    void replacement() {
        chat(CLUE);
        chat("[NPC] Puzzler: " + "▶".repeat(10));
        assertEquals(171L, values.get(Puzzler.X).orElseThrow());
        assertEquals(List.of(new Shape.Outline(Box.block(171, 195, 135), 0xff55aaff, true, true)),
                shapes().stream().filter(Shape.Outline.class::isInstance).toList());
    }

    @Test
    void onlyTargetBreakClears() {
        var mined = listen("mined");
        chat(CLUE);
        now += 3500;
        game.kernel().events().post(new BlockBroken("minecraft:stone", new Vec3(183, 195, 138), now));
        assertTrue(mined.isEmpty());
        assertTrue(values.get(Puzzler.ACTIVE).orElseThrow());
        game.kernel().events().post(new BlockBroken("minecraft:stone", new Vec3(182, 195, 138), now));
        cleared();
        assertEquals(List.of(Map.of("x", 182L, "y", 195L, "z", 138L, "block", "minecraft:stone",
                "seconds", 3L)), mined);
    }

    @Test
    void timeoutAndNeverExpire() {
        var expired = listen("expired");
        chat(CLUE);
        now += 600_001;
        game.ticks(20);
        cleared();
        assertEquals(List.of(Map.of()), expired);
        game.kernel().settings().set(Puzzler.TIMEOUT_MINUTES, 0L);
        chat(CLUE);
        now += 86_400_000;
        game.ticks(20);
        assertTrue(values.get(Puzzler.ACTIVE).orElseThrow());
        assertEquals(1, expired.size());
    }

    @Test
    void distanceTracksAvailability() {
        chat(CLUE);
        assertTrue(values.get(Puzzler.DISTANCE).isEmpty());
        feet = new Vec3(182.5, 196, 148.5);
        game.ticks(20);
        assertEquals(10L, values.get(Puzzler.DISTANCE).orElseThrow());
        feet = null;
        game.ticks(20);
        assertTrue(values.get(Puzzler.DISTANCE).isEmpty());
    }

    @Test
    void leavingAndOtherIslands() {
        chat(CLUE);
        for (String mode : List.of("hub", "mining_1")) {
            island(mode);
            assertTrue(game.services().waypoints().on(MiningTab.DWARVEN_MINES).isEmpty());
            assertTrue(shapes().isEmpty());
            chat(CLUE);
            assertTrue(values.get(Puzzler.X).isEmpty());
            assertTrue(shapes().isEmpty());
        }
        assertEquals(1, game.alerts().size());
    }

    @Test
    void serverChange() {
        chat(CLUE);
        server("m1A");
        assertTrue(values.get(Puzzler.ACTIVE).orElseThrow());
        server("m2B");
        cleared();
    }

    @Test
    void lateProfileAndSwitch() {
        chat(CLUE);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(values.get(Puzzler.ACTIVE).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        cleared();
    }

    @Test
    void relayIgnored() {
        chat("[MVP+] Someone: " + CLUE);
        cleared();
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void manualReset() {
        chat(CLUE);
        game.services().triggers().fire(Id.of("mining.puzzler_reset"), Map.of());
        cleared();
    }

    @Test
    void theServerBreaksTheTarget() {
        var mined = listen("mined");
        chat(CLUE);
        ServerMining.gone(game, "minecraft:stone", new Vec3(182, 195, 138), now);
        assertTrue(mined.isEmpty());
        ServerMining.own(game, "minecraft:stone", new Vec3(182, 195, 138), now);
        cleared();
        assertEquals(1, mined.size());
    }
}
