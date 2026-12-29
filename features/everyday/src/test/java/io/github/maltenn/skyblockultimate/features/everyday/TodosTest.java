package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TodosTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-03-08T08:59:59Z");
    private ReplayHarness game;
    private Settings settings;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith("todos.")) {
                events.add(id.value());
                fields.add(data);
            }
        });
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void edit(String input) {
        settings.set(Todos.TASKS, TodoCommand.run(settings.get(Todos.TASKS), input).saved());
    }

    private Object value(String key) {
        return game.session().values().get(Id.of("todos." + key)).orElse(null);
    }

    private void mark(String id, boolean done) {
        game.services().triggers().fire(Id.of("everyday.todo_mark"), Map.of("id", id, "done", done));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private String card() { return Todos.content(game.session().values()).toString(); }

    @Test void manualProgressAndUndo() {
        assertEquals(Element.EMPTY, Todos.content(game.session().values()));
        edit("add x Task");
        edit("count x 3");
        mark("x", true);
        assertEquals(Map.of("id", "x", "label", "Task", "source", "manual", "progress", 1L,
                "count", 3L, "finished", false, "open", 1L), fields.getFirst());
        mark("x", true);
        assertEquals(1L, value("open"));
        mark("x", true);
        mark("x", true);
        assertEquals(1L, value("done"));
        assertNull(value("next"));
        assertEquals(List.of("todos.done", "todos.done", "todos.done", "todos.all_done"), events);
        mark("x", false);
        assertEquals("todos.undone", events.getLast());
        assertEquals("Task", value("next"));
        assertTrue(card().contains("2/3"));
        edit("remove x");
        edit("add x Again");
        assertEquals(0L, value("done"));
    }

    @Test void ticksFromTheLobbyBelongToTheProfileThatIsJoined() {
        edit("add bank Bank");
        edit("add runs Runs");
        edit("count runs 3");
        edit("add minions Minions");
        profile("Apple", 1);
        mark("runs", true);
        // A new game: nothing names a profile in the main lobby.
        String tasks = settings.get(Todos.TASKS);
        game.services().flush();
        start();
        settings.set(Todos.TASKS, tasks);
        mark("bank", true);
        mark("runs", true);
        mark("minions", true);
        mark("minions", false);
        assertEquals(1L, value("done"));
        profile("Apple", 1);
        assertEquals(1L, value("done"));
        assertTrue(card().contains("2/3"), card());
        assertEquals(2L, value("open"));
        // Only once, and only on this profile.
        profile("Pear", 2);
        assertEquals(0L, value("done"));
        assertTrue(card().contains("0/3"), card());
        profile("Apple", 1);
        assertTrue(card().contains("2/3"), card());
        assertEquals(1L, value("done"));
    }

    @Test void typedAndFiltered() {
        edit("template mining");
        edit("add item Special");
        edit("on item mining.fetchur_done item=Wool");
        var id = Id.of("mining.fetchur_done");
        game.services().triggers().fire(id, Map.of("item", "Stone"));
        assertEquals(1L, value("done"));
        assertEquals("trigger", fields.getFirst().get("source"));
        game.services().triggers().fire(id, Map.of("item", "wOOL"));
        assertEquals(2L, value("done"));
        assertEquals(1, Collections.frequency(events, "todos.all_done"));
    }

    @Test void subscriptions() throws ReflectiveOperationException {
        var registry = game.services().triggers();
        var field = registry.getClass().getDeclaredField("all");
        field.setAccessible(true);
        var listeners = (List<?>) field.get(registry);
        int before = listeners.size();
        edit("add x Test");
        assertEquals(before, listeners.size());
        edit("on x mining.fetchur_done");
        assertEquals(before + 1, listeners.size());
        edit("off x");
        assertEquals(before, listeners.size());
    }

    @Test void literalChat() {
        edit("add x Test");
        edit("chat x a.*b");
        chat("[SBU] a.*b");
        chat("axxb");
        assertTrue(events.isEmpty());
        chat("prefix A.*B suffix");
        chat("a.*b");
        assertEquals("chat", fields.getFirst().get("source"));
        assertEquals(List.of("todos.done", "todos.all_done"), events);
    }

    @Test void textOnScreenCountsWhenItAppears() {
        edit("add boss Slayer boss");
        edit("count boss 3");
        edit("chat boss sidebar: Boss slain");
        edit("add fuel Refuel");
        edit("chat fuel bar: drill fuel * empty");
        var title = GameText.of("SKYBLOCK");
        Runnable slain = () -> game.accept(new Facts.Scoreboard(title, List.of(GameText.of("Slayer Quest"), GameText.of(" Boss slain!"))));
        Runnable fighting = () -> game.accept(new Facts.Scoreboard(title, List.of(GameText.of("Slayer Quest"), GameText.of(" Slay the boss!"))));
        slain.run();
        assertTrue(events.isEmpty(), "already there at the first look");
        advance(4);
        chat("Boss slain in chat does not count");
        fighting.run();
        slain.run();
        slain.run();
        assertEquals(List.of("todos.done"), events);
        assertEquals("sidebar", fields.getFirst().get("source"));
        fighting.run();
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        slain.run();
        assertEquals(1, events.size(), "a warp starts over");
        advance(4);
        fighting.run();
        slain.run();
        assertEquals(2, events.size());
        Runnable bar = () -> game.accept(new Facts.Chat(GameText.of("Drill Fuel is EMPTY"), true));
        game.accept(new Facts.Chat(GameText.of("1,000/1,000 Health"), true));
        bar.run();
        bar.run();
        assertEquals("bar", fields.getLast().get("source"));
        assertEquals(3, events.size());
        assertThrows(IllegalArgumentException.class, () -> edit("chat fuel tab: ab"));
    }

    private void tab(String... lines) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of(lines).map(GameText::of).toList()));
    }

    @Test void theHeadingOfATabSectionCounts() {
        edit("add fiesta Fiesta");
        edit("chat fiesta tab: Mining Fiesta");
        tab("Info", "Event: Jacob's Contest", " Ends In: 5m");
        advance(4);
        tab("Info", "Event: Mining Fiesta", " Ends In: 1h");
        assertEquals(List.of("todos.done", "todos.all_done"), events);
    }

    @Test void aTabSectionThatOnlyComesWithItsTextCounts() {
        edit("add sale Fire Sale");
        edit("count sale 3");
        edit("chat sale tab: Blazing Fury");
        tab("Info", "Skills: Farming 50");
        advance(4);
        String[] sale = {"Info", "Skills: Farming 50", "Fire Sales: (1)", " Blazing Fury: 5m"};
        tab(sale);
        assertEquals(List.of("todos.done"), events);
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        tab(sale);
        advance(4);
        tab(sale);
        assertEquals(1, events.size(), "a warp starts over");
    }

    @Test void aTextThatComesRightAfterTheTaskWasAddedCounts() {
        var title = GameText.of("SKYBLOCK");
        game.accept(new Facts.Scoreboard(title, List.of(GameText.of("Slayer Quest"), GameText.of(" Slay the boss!"))));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.of("Info", "Quests:", " Aranya: WAITING").map(GameText::of).toList()));
        advance(4);
        edit("add boss Slayer boss");
        edit("chat boss sidebar: Boss slain");
        edit("add quest Quest");
        edit("chat quest tab: Aranya: done");
        game.accept(new Facts.Scoreboard(title, List.of(GameText.of("Slayer Quest"), GameText.of(" Boss slain!"))));
        assertEquals("sidebar", fields.getLast().get("source"));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.of("Info", "Quests:", " Aranya: DONE").map(GameText::of).toList()));
        assertTrue(fields.stream().anyMatch(data -> "tab".equals(data.get("source"))), fields.toString());
    }

    /** Many sections are only a header, and both places lose their icons (live recording 2026-12-14). */
    @Test void aTabHeaderCountsAndIconsDoNotMatter() {
        Consumer<String> tab = event -> game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.of("Info", "Area: Hub", " Gems: 298", event).map(GameText::of).toList()));
        Consumer<String> side = area -> game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Late Winter 1st"), GameText.of(" \uE067 " + area))));
        tab.accept("Event: Harvest Feast");
        side.accept("Village");
        advance(4);
        edit("add feast Feast");
        edit("chat feast tab: Event: Spooky");
        edit("add mine Mine");
        edit("chat mine sidebar: \uE067 Coal Mine");
        assertTrue(fields.isEmpty());
        tab.accept("Event: Spooky Festival");
        assertEquals("tab", fields.getLast().get("source"));
        side.accept("Coal Mine");
        assertTrue(fields.stream().anyMatch(data -> "sidebar".equals(data.get("source"))), fields.toString());
    }

    @Test void resetsAndFallback() {
        edit("add x Test");
        edit("reset x daily 5");
        settings.set(Todos.ZONE, "bad zone");
        assertTrue(card().contains("America/New_York"));
        mark("x", true);
        assertEquals(1L, value("next_reset_seconds"));
        advance(1);
        advance(1);
        assertEquals(1L, value("open"));
        assertEquals(1, Collections.frequency(events, "todos.reopened"));
        assertNull(value("next_reset_seconds"));
        edit("reset x hours 4");
        mark("x", true);
        advance(14399);
        assertEquals(1L, value("done"));
        advance(1);
        assertEquals(2, Collections.frequency(events, "todos.reopened"));
    }

    @Test void profilesAndIslands() {
        profile("Apple", 1);
        edit("add x Test");
        mark("x", true);
        profile("Pear", 2);
        assertEquals(0L, value("done"));
        profile("Apple", 1);
        assertEquals(1L, value("done"));
        edit("only x garden");
        assertEquals(0L, value("total"));
        assertEquals(Element.EMPTY, Todos.content(game.session().values()));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        assertEquals(1L, value("done"));
        assertEquals(List.of("todos.done", "todos.all_done"), events);
    }

    @Test void theCardRestsUntilTheChatOpens() {
        edit("add x Test");
        var id = Id.of("everyday.todos");
        frame();
        assertFalse(game.hud().happening(id), "an open task alone is no reason");
        game.hud().setChatOpen(true);
        frame();
        assertTrue(game.hud().happening(id));
    }

    private void frame() {
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null);
    }

    @Test void compactCard() {
        for (int i = 0; i < 5; i++) edit("add t" + i + " Test" + i);
        mark("t0", true);
        mark("t1", true);
        settings.set(Todos.MAX_ROWS, 1L);
        assertTrue(card().contains("2/5"));
        assertTrue(card().contains("Test2"));
        assertTrue(card().contains("+4 more"));
        settings.set(Todos.SHOW_DONE, false);
        assertTrue(card().contains("+2 more"));
    }
}
