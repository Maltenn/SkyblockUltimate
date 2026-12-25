package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ArrowAlign.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ArrowAlignTest {
    private static final String GOLDOR = "[BOSS] Goldor: Who dares trespass into my domain?";
    private static final String COMPLETE = "Alex completed a device! (1/7)";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.arrow_align"))).toList());
        game = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        floor("F7");
    }

    @AfterEach
    void noErrors() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: 1m"))));
    }

    private void read(String... rows) {
        var entities = new ArrayList<SeenEntity>();
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                char kind = rows[r].charAt(c);
                if (kind == '.') continue;
                String item = kind == 'S' ? ArrowBoard.START : kind == 'E' ? ArrowBoard.END : ArrowBoard.ARROW;
                entities.add(new SeenEntity(r * 5 + c, SeenEntity.ITEM_FRAME, item, c, 70 - r, 0, 0, 0,
                        (Character.isDigit(kind) ? kind : '0') + ":south", null));
            }
        }
        game.accept(new Facts.Entities("Me", 0, 70, 3, entities));
    }

    private List<Map<String, Object>> listen(String event) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.arrow_" + event), events::add);
        return events;
    }

    private List<Shape> shapes() {
        var shapes = game.services().worldShapes().shapes();
        for (var shape : shapes) {
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
            else {
                var label = assertInstanceOf(Shape.Label.class, shape);
                assertFalse(label.throughWalls());
                assertFalse(label.showDistance());
            }
        }
        return shapes;
    }

    private void inactive() {
        assertTrue(game.session().mobs().watchedFrames().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(EXACT).isEmpty());
        assertTrue(values.get(CLICKS_LEFT).isEmpty());
        assertTrue(values.get(FRAMES_LEFT).isEmpty());
    }

    @Test
    void goldorToCore() {
        var found = listen("found");
        var done = listen("done");
        var learned = listen("learned");
        inactive();
        game.accept(chat(GOLDOR));
        assertEquals(ArrowBoard.IDS, game.session().mobs().watchedFrames());
        assertEquals("waiting", values.get(STATE).orElseThrow());
        read("S70E");
        assertEquals("solved", values.get(STATE).orElseThrow());
        assertEquals(2L, values.get(FRAMES_LEFT).orElseThrow());
        assertEquals(List.of("2", "1"), shapes().stream().map(s -> ((Shape.Label) s).text()).toList());
        assertEquals(Map.of("frames", 2L, "clicks", 3L, "exact", true), found.getFirst());
        game.accept(chat(COMPLETE));
        assertEquals("", settings.get(LEARNED));
        read("S00E");
        assertEquals(2L, values.get(CLICKS_LEFT).orElseThrow());
        now = 2500;
        read("S11E");
        read("S11E");
        assertEquals("done", values.get(STATE).orElseThrow());
        assertEquals(0L, values.get(CLICKS_LEFT).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertEquals(List.of(Map.of("seconds", 2L, "clicks", 3L)), done);
        assertEquals(1, found.size());
        game.accept(chat(COMPLETE));
        assertFalse(settings.get(LEARNED).isEmpty());
        assertEquals(1, learned.size());
        game.accept(chat("The Core entrance is opening!"));
        game.accept(chat(COMPLETE));
        inactive();
    }

    @Test
    void gatesAndDisable() {
        floor("F5");
        game.accept(chat(GOLDOR));
        game.accept(chat(COMPLETE));
        inactive();
        floor("M7");
        game.accept(chat("Bob activated a terminal! (3/7)"));
        read("S0E");
        assertEquals("solved", values.get(STATE).orElseThrow());
        floor("F7");
        inactive();
        game.accept(chat(GOLDOR));
        read("S0E");
        settings.set(Setting.toggle("dungeons.arrow_align.enabled", true), false);
        game.kernel().features().refresh();
        inactive();
    }

    @Test
    void instantDisplaySettingsAndLostBoard() {
        game.accept(chat(GOLDOR));
        read("S10E");
        assertEquals("1 frame left", values.get(CARD).orElseThrow().hint());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(1L, values.get(CLICKS_LEFT).orElseThrow());
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        settings.set(COLOR_NEXT, "ABCDEF");
        settings.set(SHOW_DONE, true);
        settings.set(MARKS, true);
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(0xFFABCDEF, ((Shape.Label) shapes().getLast()).argb());
        settings.set(HUD, true);
        read();
        assertEquals("waiting", values.get(STATE).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(shapes().isEmpty());
        read("S0.E");
        assertEquals("no_solution", values.get(STATE).orElseThrow());
        assertTrue(shapes().isEmpty());
        game.session().mobs().framedItemsAvailable(false);
        read();
        assertEquals("unavailable", values.get(STATE).orElseThrow());
        assertEquals("Cannot read the arrows", values.get(CARD).orElseThrow().hint());
    }

    @Test
    void ambiguousThenLearnedOnNextRun() {
        game.accept(chat(GOLDOR));
        read("E3E", ".S.");
        assertEquals("unsure", values.get(STATE).orElseThrow());
        assertEquals("2?", ((Shape.Label) shapes().getFirst()).text());
        assertEquals(2L, values.get(CLICKS_LEFT).orElseThrow());
        settings.set(COLOR_UNSURE, "80112233");
        assertEquals(0x80112233, ((Shape.Label) shapes().getFirst()).argb());
        read("E5E", ".S.");
        assertEquals("done", values.get(STATE).orElseThrow());
        settings.set(LEARN, false);
        game.accept(chat(COMPLETE));
        assertTrue(settings.get(LEARNED).isEmpty());
        settings.set(LEARN, true);
        game.accept(chat(COMPLETE));
        floor("M7");
        game.accept(chat(GOLDOR));
        read("E0E", ".S.");
        assertTrue(values.get(EXACT).orElseThrow());
        assertEquals("5", ((Shape.Label) shapes().getFirst()).text());
        settings.set(LEARNED, "");
        assertEquals("1?", ((Shape.Label) shapes().getFirst()).text());
    }
}
