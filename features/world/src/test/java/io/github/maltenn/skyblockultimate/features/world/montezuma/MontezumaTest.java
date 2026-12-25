package io.github.maltenn.skyblockultimate.features.world.montezuma;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.world.GeneratedModule;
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

class MontezumaTest {
    private static final String FOUND = "You found a piece of Montezuma's soul!";
    private static final String ALREADY = "You have already found this Montezuma soul piece!";

    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private Vec3 feet = beside(5);
    private ValuePublisher<SkyblockItem> held;
    private final List<Map<String, Object>> finds = new ArrayList<>(), complete = new ArrayList<>();

    @BeforeEach
    void boot() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(Montezuma.PIECE_FOUND, finds::add);
        triggers.listen(Montezuma.ALL_FOUND, complete::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        warp("rift", 1);
        held = values.publish(SkyblockValues.HELD_ITEM);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private static Vec3 beside(int piece) { return PieceCatalog.BUNDLED.get(piece - 1).center().add(2, 0, 0); }
    private void warp(String island, int profile) {
        game.warp("mini1A", island, profile == 1 ? "Apple" : "Banana", "00000000-0000-0000-0000-00000000000" + profile);
    }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void later(long seconds) {
        now += seconds * 1000;
        game.ticks(20);
    }
    private void detector(String count) {
        held.set(new SkyblockItem(Montezuma.DETECTOR, Optional.empty(), "Dead Cat Detector", List.of("Ability: Meownar RIGHT CLICK",
                "Found: " + count + " Soul Pieces"), 1, Optional.empty(), "", false, Optional.empty(), 0, 0, false,
                Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }
    private long count(Class<? extends Shape> type) {
        return game.services().worldShapes().shapes().stream().filter(type::isInstance).count();
    }
    private Optional<Montezuma.View> card() { return values.get(Montezuma.VIEW); }
    private long found() { return values.get(Montezuma.FOUND).orElseThrow(); }

    @Test
    void quietUntilThePlayerLooksForPieces() {
        later(1);
        assertTrue(card().isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        detector("0/9");
        assertEquals("Dreadfarm", card().orElseThrow().next());
        assertEquals(1, count(Shape.Outline.class));
        assertEquals(1, count(Shape.Beam.class));
        now += Montezuma.LASTS * 2;
        later(1);
        assertTrue(card().isPresent(), "it stays while the detector is in hand");
        held.clear();
        now += Montezuma.LASTS / 2;
        later(1);
        assertTrue(card().isPresent());
        now += Montezuma.LASTS;
        later(1);
        assertTrue(card().isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.said().isEmpty(), game.said().toString());
    }

    @Test
    void aFindTicksItsPlaceAndLeadsOn() {
        chat(FOUND);
        assertEquals(List.of(Map.of("index", 5L, "zone", "Dreadfarm", "found", 1L, "left", 8L)), finds);
        assertNotEquals("Dreadfarm", card().orElseThrow().next());
        assertTrue(game.said().stream().anyMatch(s -> s.contains("Montezuma 1/9")), game.said().toString());
        // The piece lies in the room behind the bookshelf, eleven blocks on.
        feet = PieceCatalog.BUNDLED.get(6).center().add(-6, -9, -2);
        chat(ALREADY);
        assertEquals(2, found());
        assertEquals(1, finds.size(), "what the game knew is no news");
    }

    @Test
    void theDetectorsCountWins() {
        detector("6/9");
        assertEquals(6, found());
        assertEquals(6, card().orElseThrow().unknown());
        chat(ALREADY);
        assertEquals(6, found());
        assertEquals(5, card().orElseThrow().unknown());
        detector("0/9");
        assertEquals(6, found(), "not less than what is ticked, but 0 is less than one tick");
        detector("9/9");
        assertTrue(card().isEmpty());
        assertTrue(finds.isEmpty() && complete.isEmpty());
    }

    @Test
    void theStillnessComesLast() {
        var book = new PieceBook();
        assertTrue(book.ahead().stream().noneMatch(p -> p.zone().equals("Living Stillness")));
        for (var piece : PieceCatalog.BUNDLED) if (piece.index() != 8) book.find(Optional.of(piece.center()), false);
        assertEquals("Living Stillness", book.ahead().getFirst().zone());
    }

    @Test
    void theLastPieceEndsIt() {
        detector("8/9");
        chat(FOUND);
        assertEquals(1, complete.size());
        assertTrue(card().isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        detector("9/9");
        assertEquals(1, complete.size());
        assertTrue(game.said().stream().anyMatch(s -> s.contains("All of Montezuma's soul")), game.said().toString());
    }

    @Test
    void aDetectorThatCountsBeforeTheChatLineCountsThePieceOnce() {
        detector("7/9");
        detector("8/9");
        chat(FOUND);
        assertEquals(8, found());
        assertTrue(card().isPresent(), "one is still missing");
        later(10);
        detector("9/9");
        chat(FOUND);
        assertEquals(1, complete.size());
        detector("9/9");
        assertEquals(9, found());
    }

    @Test
    void profilesWarpsAndRestart() {
        chat(FOUND);
        warp("hub", 1);
        assertTrue(values.get(Montezuma.FOUND).isEmpty());
        warp("rift", 1);
        assertEquals(1, found());
        assertTrue(card().isPresent(), "a warp does not end it");
        warp("rift", 2);
        assertEquals(0, found());
        assertTrue(card().isEmpty());
        game.services().flush();
        clean();
        boot();
        assertEquals(1, found());
        assertTrue(card().isEmpty(), "a new session starts quiet");
    }

    @Test
    void commandAndSettings() {
        var commands = game.services().modCommands();
        assertEquals("Montezuma 0/9", commands.run("montezuma").text());
        assertTrue(card().isPresent());
        settings.set(Montezuma.BEAM, false);
        assertEquals(0, count(Shape.Beam.class));
        settings.set(Montezuma.MARKERS, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(card().isPresent());
        assertEquals("Montezuma 9/9", commands.run("montezuma all").text());
        assertTrue(card().isEmpty());
        assertEquals("Montezuma 0/9", commands.run("montezuma none").text());
        assertFalse(commands.run("montezuma some").done());
    }

    @Test
    void damagedData() {
        assertEquals(9, PieceCatalog.BUNDLED.size());
        assertTrue(PieceCatalog.parse("1,A,1,2,3,hint,X,").isEmpty());
        assertTrue(PieceCatalog.parse("1,A,1,2,x,hint,X,").isEmpty());
        assertEquals(0, PieceBook.restore("12", "3").found());
        assertEquals(0, PieceBook.restore("a", "").found());
        assertEquals(3, PieceBook.restore("1,2", "3").found());
    }
}
