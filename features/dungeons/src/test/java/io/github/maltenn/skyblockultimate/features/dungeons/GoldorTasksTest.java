package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.GoldorTasks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GoldorTasksTest {
    private static final String START = "[BOSS] Goldor: Who dares trespass into my domain?";
    private static final String END = " ☠ Defeated Necron in 6m 23s";
    private static final String CORE = "The Core entrance is opening!";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private long now;

    private void setup(Path dir, boolean times) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.terminal_hud"))
                        || times && f.id().equals(Id.of("dungeons.term_times"))).toList());
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        mode("dungeon");
        floor("F7", "1m");
        for (String key : List.of("task_done", "last_task", "gate_destroyed", "section_done", "phase_done", "split")) {
            events.put(key, new ArrayList<>());
            game.services().triggers().listen(Id.of(key.equals("split") ? "dungeon.term_section_done" :
                    "dungeon.p3_" + key), events.get(key)::add);
        }
    }

    private void mode(String mode) {
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, mode, null));
    }

    private void floor(String floor, String elapsed) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: " + elapsed))));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private String card() { return content(values).toString(); }

    private void tags(boolean open) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, open ? List.of(new Facts.SeenEntity(
                7, Facts.SeenEntity.NAME_TAG, "Inactive Terminal", 14, 64, 0, .5, 1)) : List.of()));
    }

    private void clear() {
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(DONE).isEmpty());
        assertTrue(values.get(NEAREST).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void overview(@TempDir Path dir) {
        setup(dir, false);
        chat(START);
        assertTrue(game.session().mobs().wanted());
        tags(true);
        assertTrue(card().contains("Section 1/4"));
        assertTrue(card().contains("Terminal · 14 m"));
        assertEquals("terminal", values.get(NEAREST).orElseThrow());
        assertEquals(14.0, values.get(NEAREST_DISTANCE).orElseThrow());
        var shapes = game.services().worldShapes().shapes();
        assertEquals(2, shapes.size());
        assertFalse(((Shape.Outline) shapes.getFirst()).throughWalls());
        assertFalse(((Shape.Label) shapes.getLast()).throughWalls());
        settings.set(MARK_TERMINALS, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(MARK_TERMINALS, true);
        assertEquals(2, game.services().worldShapes().shapes().size());
        tags(false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        tags(true);
        settings.set(SHOW_NEAREST, false);
        assertFalse(card().contains("Nearest"));
        settings.set(COMPACT, true);
        assertTrue(card().contains("Term 0/4"));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        chat("mE activated a terminal! (1/7)");
        settings.set(HUD, true);
        values.publish(HudWidget.EXPANDED).set(true);
        assertTrue(card().contains("(you)"));
        settings.set(TALLY, false);
        assertFalse(card().contains("(you)"));
        settings.set(TALLY, true);
        assertEquals(true, events.get("task_done").getFirst().get("by_you"));
        for (int i = 2; i <= 4; i++) chat("Bob activated a terminal! (" + i + "/7)");
        chat("Bob activated a lever! (5/7)");
        chat("Bob completed a device! (6/7)");
        chat("Bob completed a device! (6/7)");
        assertEquals(1, events.get("last_task").size());
        assertEquals("lever", events.get("last_task").getFirst().get("kind"));
        assertEquals(true, events.get("task_done").getLast().get("early"));
        var line = ValueKey.of("sbu.alert.line", String.class);
        assertEquals("Last task: lever", values.get(line).orElseThrow());
        assertEquals(1L, values.get(ValueKey.of("sbu.alert.line_count", Long.class)).orElseThrow());
        assertEquals(1L, values.get(LEFT).orElseThrow());
        assertEquals(0L, values.get(TERMINALS_LEFT).orElseThrow());
        assertEquals(1L, values.get(LEVERS_LEFT).orElseThrow());
        assertTrue(values.get(DEVICE_DONE).orElseThrow());
        chat("Bob activated a lever! (7/7)");
        assertEquals("waiting_gate", values.get(STATE).orElseThrow());
        assertEquals("closed", values.get(GATE).orElseThrow());
        chat("The gate has been destroyed!");
        assertEquals(false, events.get("gate_destroyed").getFirst().get("early"));
        assertEquals(Map.of("section", 1L, "terminals", 4L, "levers", 2L, "device", true,
                "unassigned", 0L, "mine", 1L), events.get("section_done").getFirst());
        assertEquals(2L, values.get(SECTION).orElseThrow());
        assertEquals(8L, values.get(TOTAL).orElseThrow());
        settings.set(ALERT_LAST, false);
        game.ticks(41);
        chat("Bob activated a terminal! (7/8)");
        assertEquals(2, events.get("last_task").size());
        assertTrue(values.get(line).isEmpty());
        chat(CORE);
        clear();
        assertEquals(Map.of("tasks", 9L, "mine", 1L), events.get("phase_done").getFirst());
        assertTrue(card().contains("Terminals done"));
        game.ticks(159);
        assertTrue(card().contains("1 device early"));
        game.ticks(1);
        assertSame(Element.EMPTY, content(values));
    }

    private Facts.SeenEntity tag(int id, String text, int x, int y, int z) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.NAME_TAG, text, x, y, z, .5, 1);
    }

    private void see(Facts.SeenEntity... tags) {
        game.accept(new Facts.Entities("Me", 100, 113, 80, List.of(tags)));
    }

    @Test
    void namesTheOpenTasksOfTheSection(@TempDir Path dir) {
        setup(dir, false);
        chat(START);
        var first = tag(1, "Inactive Terminal", 110, 115, 73);
        var third = tag(2, "Inactive Terminal", 90, 114, 92);
        // Section 2's first terminal and a device nobody listed.
        var later = tag(3, "Inactive Terminal", 68, 110, 121);
        see(later);
        assertTrue(values.get(NEAREST).isEmpty(), "not to be done yet");
        assertEquals("S2 Terminal 1", ((Shape.Label) game.services().worldShapes().shapes().getLast()).text());
        see(first, third, later);
        assertEquals("Terminal 1", values.get(NEAREST_NAME).orElseThrow());
        assertEquals("terminal", values.get(NEAREST).orElseThrow());
        assertTrue(card().contains("0/4 · open 1, 3"), card());
        for (int i = 1; i <= 3; i++) chat("Bob activated a terminal! (" + i + "/7)");
        chat("Bob activated a lever! (4/7)");
        chat("Bob activated a lever! (5/7)");
        see(third, later);
        chat("Bob completed a device! (6/7)");
        assertEquals("Terminal 3", events.get("last_task").getFirst().get("task"));
        assertEquals("Last task: terminal 3", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        see(later);
        chat("Bob activated a terminal! (7/7)");
        chat("The gate has been destroyed!");
        assertEquals("Terminal 1", values.get(NEAREST_NAME).orElseThrow());
        assertEquals("Terminal 1", ((Shape.Label) game.services().worldShapes().shapes().getLast()).text());
        assertFalse(((Shape.Label) game.services().worldShapes().shapes().getLast()).throughWalls());
        chat(CORE);
        clear();
        assertTrue(values.get(NEAREST_NAME).isEmpty());
    }

    /** Chat comes before the tag goes: the only name in sight can be the terminal that was just done, or an old one. */
    @Test
    void theLastTaskIsNotNamedAfterADoneOne(@TempDir Path dir) {
        setup(dir, false);
        chat(START);
        var second = tag(1, "Inactive Terminal", 110, 121, 79);
        for (int i = 1; i <= 2; i++) chat("Bob activated a lever! (" + i + "/7)");
        chat("Bob completed a device! (3/7)");
        chat("Bob activated a terminal! (4/7)");
        chat("Bob activated a terminal! (5/7)");
        see(second);
        chat("Me activated a terminal! (6/7)");
        assertEquals("", events.get("last_task").getFirst().get("task"));
        assertEquals("Last task: terminal", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());

        // Section 2: seen long ago from afar, done since, and the last task is a terminal we never saw.
        see();
        chat("Bob activated a terminal! (7/7)");
        chat("The gate has been destroyed!");
        see(tag(3, "Inactive Terminal", 40, 125, 122));
        now += 250;
        see();
        for (int i = 1; i <= 4; i++) chat("Bob activated a terminal! (" + i + "/8)");
        assertTrue(card().contains("open 4"), "remembered: " + card());
        chat("Bob activated a lever! (5/8)");
        chat("Bob activated a lever! (6/8)");
        chat("Bob completed a device! (7/8)");
        assertEquals("terminal", events.get("last_task").getLast().get("kind"));
        assertEquals("", events.get("last_task").getLast().get("task"));
        chat(CORE);
    }

    @Test
    void scopeAndResets(@TempDir Path dir) {
        setup(dir, false);
        chat("Bob activated a lever! (3/7)");
        assertTrue(card().contains("Section not known"));
        assertTrue(values.get(SECTION).isEmpty());
        assertEquals(false, events.get("task_done").getFirst().get("by_you"));
        tags(true);
        chat(END);
        clear();
        floor("F6", "1m");
        chat(START);
        clear();
        floor("M7", "1m");
        chat(START);
        assertTrue(game.session().mobs().wanted());
        tags(true);
        floor("M7", "1s");
        clear();
        chat("[BOSS] Storm: I should have known that I stood no chance.");
        chat("Bob activated a lever! (1/7)");
        chat(START);
        assertEquals(1L, values.get(DONE).orElseThrow());
        tags(true);
        mode("hub");
        clear();
        chat(START);
        clear();
    }

    @Test
    void disable(@TempDir Path dir) {
        setup(dir, false);
        chat(START);
        tags(true);
        settings.set(Setting.toggle("dungeons.terminal_hud.enabled", true), false);
        game.kernel().features().refresh();
        clear();
        assertSame(Element.EMPTY, content(values));
    }

    @Test
    void alongsideTimes(@TempDir Path dir) {
        setup(dir, true);
        chat(START);
        tags(false);
        now = 1000;
        chat("Me activated a terminal! (1/7)");
        now = 5000;
        chat("Bob activated a lever! (7/7)");
        assertEquals(1L, values.get(TermTimes.MINE).orElseThrow());
        assertEquals("waiting_gate", values.get(STATE).orElseThrow());
        chat("The gate has been destroyed!");
        assertEquals(5.0, events.get("split").getFirst().get("seconds"));
        chat(CORE);
        clear();
    }

    private static final String PROFILE = "0b1e2f34-0000-0000-0000-000000000000";

    private void join(String elapsed) {
        game.accept(new Facts.Location("mini77CK", "SKYBLOCK", null, "dungeon", null));
        board(elapsed);
    }

    private void board(String elapsed) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 m77CK"),
                GameText.of(" \u23e3 The Catacombs (F7)"), GameText.of("Time Elapsed: " + elapsed))));
    }

    private void rejoin(int away, String elapsed) {
        now += away * 1000L;
        game.warp("mini77CK", "dungeon", "Mango", PROFILE);
        assertTrue(values.get(DONE).isEmpty());
        if (elapsed != null) board(elapsed);
    }

    @Test
    void aRejoinGoesOnWithTheSection(@TempDir Path dir) {
        setup(dir, false);
        join("5m 0s");
        game.accept(new Facts.Entities("Me", 100, 113, 80, List.of()));
        chat(START);
        for (int i = 1; i <= 4; i++) chat((i == 1 ? "Me" : "Bob") + " activated a terminal! (" + i + "/7)");
        rejoin(15, null);
        // Heard before the sidebar.
        chat("Bob activated a lever! (5/7)");
        board("5m 15s");
        assertTrue(game.session().mobs().wanted());
        assertEquals(1L, values.get(SECTION).orElseThrow());
        assertEquals(5L, values.get(DONE).orElseThrow());
        assertEquals(0L, values.get(TERMINALS_LEFT).orElseThrow());
        assertEquals(1L, values.get(LEVERS_LEFT).orElseThrow());
        chat("Bob activated a lever! (6/7)");
        assertEquals("device", events.get("last_task").getFirst().get("kind"));
        chat("Bob completed a device! (7/7)");
        chat("The gate has been destroyed!");
        assertEquals(2L, values.get(SECTION).orElseThrow());
        chat(CORE);
        assertEquals(7L, events.get("phase_done").getFirst().get("tasks"));
        // The Core is open: nothing comes back.
        rejoin(10, "5m 25s");
        assertSame(Element.EMPTY, content(values));
        chat("Bob activated a lever! (6/7)");
        clear();
    }

    @Test
    void whatWasMissedIsNotGuessed(@TempDir Path dir) {
        setup(dir, false);
        join("5m 0s");
        chat(START);
        chat("Bob activated a terminal! (1/7)");
        rejoin(20, "5m 20s");
        // Section 1, 3 or 4.
        chat("Bob activated a terminal! (5/7)");
        assertTrue(values.get(SECTION).isEmpty());
        assertEquals(5L, values.get(DONE).orElseThrow());
        chat("Bob activated a terminal! (1/8)");
        assertEquals(2L, values.get(SECTION).orElseThrow());
        assertEquals(1L, values.get(DONE).orElseThrow());
        rejoin(20, "5m 40s");
        // Section 2 went by, with a higher count than before.
        chat("Bob activated a terminal! (3/7)");
        assertTrue(values.get(SECTION).isEmpty() || values.get(SECTION).orElseThrow() == 3);
        assertEquals(3L, values.get(DONE).orElseThrow());
        assertTrue(values.get(TERMINALS_LEFT).orElseThrow() <= 4);
        chat("[BOSS] Necron: You went further than any human before, congratulations.");
        clear();
    }

    @Test
    void anOpenTaskInSightProvesTheSection(@TempDir Path dir) {
        setup(dir, false);
        join("5m 0s");
        chat(START);
        rejoin(20, "5m 20s");
        see(tag(1, "Inactive Terminal", 110, 115, 73));
        chat("Bob activated a terminal! (5/7)");
        assertEquals(1L, values.get(SECTION).orElseThrow());
        see();
        // Another run on the same server.
        rejoin(60, "4s");
        clear();
        assertSame(Element.EMPTY, content(values));
        chat(START);
        assertEquals(0L, values.get(DONE).orElseThrow());
        // Another server.
        game.warp("mini12AB", "dungeon", "Mango", PROFILE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 m12AB"),
                GameText.of(" \u23e3 The Catacombs (F7)"), GameText.of("Time Elapsed: 5s"))));
        clear();
    }

    @Test
    void melody(@TempDir Path dir) {
        setup(dir, false);
        chat("Party > Bob: Melody 33%");
        chat(START);
        tags(true);
        assertFalse(card().contains("Melody"), "said before the phase");
        chat("Party > [MVP+] Bob: Melody 33%");
        assertTrue(card().contains("Melody 1/3"));
        chat("Party > Me: Melody 67%");
        assertFalse(card().contains("2/3"), "you see your own");
        chat("Bob activated a lever! (1/7)");
        assertTrue(card().contains("Melody 1/3"));
        chat("Bob activated a terminal! (2/7)");
        assertFalse(card().contains("Melody"));
        chat("Party > Bob: Melody Terminal start!");
        assertTrue(card().contains("Melody"));
        settings.set(MELODY, false);
        assertFalse(card().contains("Melody"));
        settings.set(MELODY, true);
        now += 41_000;
        tags(true);
        assertFalse(card().contains("Melody"));
        chat(END);
    }
}
