package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TermTimes.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TermTimesTest {
    private static final String GOLDOR = "[BOSS] Goldor: Who dares trespass into my domain?";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private final List<Map<String, Object>> done = new ArrayList<>();
    private final List<Map<String, Object>> splits = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.term_times"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        floor("F7");
        game.services().triggers().listen(Id.of("dungeon.term_done"), done::add);
        game.services().triggers().listen(Id.of("dungeon.term_section_done"), splits::add);
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: 1m"))));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void open() { game.accept(new Facts.MenuOpened(1, GameText.of("Click in order!"), 36)); }
    private void name() { game.accept(new Facts.Entities("Me", 0, 0, 0, List.of())); }

    @Test
    void wholeSection() {
        assertSame(Element.EMPTY, content(values));
        chat(GOLDOR);
        assertTrue(game.session().mobs().wanted());
        name();
        assertFalse(game.session().mobs().wanted());
        open();
        now = 1000;
        game.accept(new Facts.MenuContents(1, List.of()));
        open();
        now = 4530;
        game.accept(new Facts.MenuClosed(1));
        now = 4700;
        chat("Me activated a terminal! (1/7)");
        assertTrue(content(values).toString().contains("Order 4.53s · first"));
        assertEquals(-1.0, done.getFirst().get("ticks"));
        assertTrue(values.get(TICKS_VALUE).isEmpty());
        chat("Bob activated a lever! (2/7)");
        open();
        now = 8910;
        chat("Me activated a terminal! (3/7)");
        game.accept(new Facts.MenuClosed(1));
        assertEquals(2, done.size());
        assertEquals(true, done.getLast().get("new_best"));
        assertEquals("order", values.get(LAST).orElseThrow());
        assertEquals(4.21, values.get(SECONDS).orElseThrow());
        assertEquals(4.21, values.get(BEST).orElseThrow());
        assertEquals(-0.32, values.get(DELTA).orElseThrow());
        chat("Bob completed a device! (4/7)");
        chat("Bob activated a terminal! (5/7)");
        chat("Bob activated a terminal! (6/7)");
        now = 12000;
        chat("Bob activated a lever! (7/7)");
        assertTrue(splits.isEmpty());
        chat("The gate has been destroyed!");
        assertEquals(Map.of("section", 1L, "seconds", 12.0, "best", 12.0, "new_best", false, "mine", 2L),
                splits.getFirst());
        assertEquals(2L, values.get(MINE).orElseThrow());
        assertEquals(2L, values.get(SECTION).orElseThrow());
        now += 500;
        game.ticks(2);
        assertEquals(0.5, values.get(SECTION_SECONDS).orElseThrow());
        assertTrue(content(values).toString().contains("2/4 · 0.50s"));
        assertTrue(content(values).toString().contains("Order 4.21s · −0.32s, new best"));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        settings.set(HUD, true);
        chat("The Core entrance is opening!");
        assertNotSame(Element.EMPTY, content(values));
        game.ticks(160);
        assertSame(Element.EMPTY, content(values));
        settings.set(Setting.toggle("dungeons.term_times.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(LAST).isEmpty());
        assertTrue(values.get(MINE).isEmpty());
    }

    @Test
    void unknownName() {
        chat(GOLDOR);
        open();
        now = 500;
        chat("Me activated a terminal! (1/7)");
        assertTrue(done.isEmpty());
        assertTrue(values.get(BEST).isEmpty());
        floor("F5");
        assertFalse(game.session().mobs().wanted());
        assertSame(Element.EMPTY, content(values));
    }

    @Test
    void wrongFloor() {
        floor("F5");
        chat(GOLDOR);
        chat("Me activated a terminal! (1/7)");
        assertSame(Element.EMPTY, content(values));
        assertTrue(values.get(MINE).isEmpty());
    }

    @Test
    void lateJoinAndServerClock() {
        floor("M7");
        chat("Bob activated a terminal! (3/8)");
        name();
        assertEquals(2L, values.get(SECTION).orElseThrow());
        assertTrue(values.get(SECTION_SECONDS).isEmpty());
        for (int i = 1; i <= 3; i++) {
            now += 1000;
            game.accept(new Facts.Network(now, 1000, null, null, null, null, null,
                    20L * i, now, List.of(), null, 0));
            if (i == 2) open();
        }
        chat("Me activated a terminal! (8/8)");
        assertEquals(20.0, values.get(TICKS_VALUE).orElseThrow(), 0.01);
        values.publish(HudWidget.EXPANDED).set(true);
        String expanded = content(values).toString();
        assertTrue(expanded.contains("20.0 ticks"));
        assertTrue(expanded.contains("Median 1.00s"));
        assertTrue(expanded.contains("You did 1"));
        settings.set(TICKS, false);
        assertFalse(content(values).toString().contains("20.0 ticks"));
        assertTrue(splits.isEmpty());
    }
}
