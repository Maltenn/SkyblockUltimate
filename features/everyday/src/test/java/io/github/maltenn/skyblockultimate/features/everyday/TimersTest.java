package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.Timers.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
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

class TimersTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.timers.enabled", true);
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private final List<String> lines = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith("timers.")) {
                events.add(id.value());
                fields.add(data);
            }
        });
        game.session().values().observe(Id.of("sbu.alert.line"), v -> v.ifPresent(x -> lines.add(x.toString())));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertEquals(List.of(), game.errors());
    }

    private Object value(String key) {
        return game.session().values().get(Id.of("timers." + key)).orElse(null);
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(2);
    }

    private void click() {
        assertTrue(game.hud().click(Id.of("everyday.timer_a")));
    }

    private void press(Setting<Boolean> key) {
        settings.set(key, true);
        assertFalse(settings.get(key));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    @Test
    void clicksPauseResumeAndDoubleClick() {
        click();
        assertEquals("running", value("a_state"));
        assertEquals("timers.started", events.getFirst());
        assertEquals(Map.of("slot", "a", "name", "Timer A", "mode", "stopwatch", "source", "click",
                "seconds", 0L, "resumed", false), fields.getFirst());
        advance(5);
        click();
        assertEquals("paused", value("a_state"));
        assertEquals(50L, fields.getLast().get("tenths"));
        advance(2);
        assertEquals(5L, value("a_seconds"));
        click();
        assertEquals(true, fields.getLast().get("resumed"));
        advance(1);
        assertEquals(6L, value("a_seconds"));
        click();
        now = now.plusMillis(200);
        click();
        assertEquals("idle", value("a_state"));
        assertNull(value("a_seconds"));
        assertEquals(1L, value("a_runs"));
        assertEquals(List.of("timers.started", "timers.paused", "timers.started", "timers.paused",
                "timers.reset"), events);
        assertTrue(game.alerts().isEmpty());
        assertTrue(lines.isEmpty());
    }

    @Test
    void finishAndSlowerRun() {
        settings.set(A_NAME, " Route ");
        press(A_TOGGLE);
        advance(5);
        press(A_FINISH);
        assertEquals(50L, value("a_last_tenths"));
        assertEquals(50L, value("a_best_tenths"));
        assertEquals("done", value("a_state"));
        assertEquals("timers.finished", events.getLast());
        assertEquals(Map.of("name", "Route", "slot", "a", "tenths", 50L, "best", true,
                "previous_best_tenths", -1L, "source", "setting"), fields.getLast());
        assertEquals(List.of("Route 0:05.0"), lines);
        assertEquals(List.of("title Route best 0:05.0", "sound LEVEL_UP"), game.alerts());
        press(A_TOGGLE);
        advance(7);
        press(A_FINISH);
        assertEquals(false, fields.getLast().get("best"));
        assertEquals(50L, fields.getLast().get("previous_best_tenths"));
        assertEquals(70L, value("a_last_tenths"));
        assertEquals(50L, value("a_best_tenths"));
        assertEquals("Route 0:07.0", lines.getLast());
        assertEquals(2, game.alerts().size());
        assertNotEquals(Element.EMPTY, content(A, game.session().values()));
        now = now.plusSeconds(10);
        game.ticks(200);
        assertEquals(Element.EMPTY, content(A, game.session().values()));
    }

    @Test
    void countdown() {
        settings.set(B_SECONDS, 10L);
        settings.set(B_WARN_SECONDS, 3L);
        press(B_TOGGLE);
        advance(7);
        advance(1);
        assertEquals(List.of("Timer B 3s left"), lines);
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(3L, fields.getLast().get("seconds_left"));
        advance(2);
        advance(1);
        assertEquals(List.of("sound PING", "title Timer B done", "sound BELL"), game.alerts());
        // The own timer shows a card, though small notices are off.
        assertTrue(game.session().values().get(Id.of("sbu.alert.toast_0")).orElseThrow().toString().contains("Timer B done"));
        assertEquals(List.of("timers.started", "timers.warning", "timers.zero"), events);
        assertEquals(0L, value("b_seconds"));
        assertEquals("done", value("b_state"));
        assertEquals(10L, fields.getLast().get("seconds"));
        press(B_FINISH);
        assertEquals("idle", value("b_state"));
    }

    @Test
    void repeatAndAlertSwitches() {
        settings.set(TITLE, false);
        settings.set(SOUND, false);
        settings.set(B_REPEAT, true);
        press(B_TOGGLE);
        advance(61);
        assertEquals(List.of("Timer B done"), lines);
        assertEquals(59L, value("b_seconds"));
        settings.set(ZERO_ALERT, false);
        advance(59);
        assertEquals("running", value("b_state"));
        assertEquals(3L, value("b_runs"));
        assertEquals(List.of("timers.started", "timers.zero", "timers.zero"), events);
        assertEquals(true, fields.getLast().get("repeat"));
        assertTrue(game.alerts().isEmpty());
        assertEquals(1, lines.size());
    }

    @Test
    void dungeonTriggers() {
        settings.set(C_START_ON, "dungeon.blood_spawned");
        settings.set(C_STOP_ON, "dungeon.blood_cleared");
        game.services().triggers().fire(Id.of("dungeon.blood_spawned"), Map.of());
        assertEquals("idle", value("c_state"));
        game.ticks(1);
        assertEquals("running", value("c_state"));
        assertEquals("trigger", fields.getLast().get("source"));
        advance(4);
        game.services().triggers().fire(Id.of("dungeon.blood_cleared"), Map.of());
        game.ticks(1);
        assertEquals("done", value("c_state"));
        assertEquals("trigger", fields.getLast().get("source"));
        assertEquals(40L, value("c_best_tenths"));
    }

    @Test
    void chainedCountdownIgnoresOwnZero() {
        settings.set(A_MODE, "countdown");
        settings.set(A_SECONDS, 1L);
        settings.set(A_START_ON, "timers.zero");
        settings.set(B_START_ON, "timers.zero");
        click();
        advance(1);
        assertEquals("idle", value("b_state"));
        game.ticks(1);
        assertEquals("done", value("a_state"));
        assertEquals("running", value("b_state"));
        assertEquals(List.of("timers.started", "timers.zero", "timers.started"), events);
    }

    @Test
    void mutualRestartDoesNotLoop() {
        settings.set(A_START_ON, "timers.started");
        settings.set(B_START_ON, "timers.started");
        settings.set(A_RESTART, true);
        settings.set(B_RESTART, true);
        click();
        game.ticks(10);
        assertEquals(List.of("timers.started", "timers.started"), events);
        assertEquals(1L, value("a_runs"));
        assertEquals(1L, value("b_runs"));
    }

    @Test
    void playerChatAndRestart() {
        settings.set(A_START_CHAT, "go");
        chat("go team");
        settings.set(A_START_CHAT, "lap begins");
        settings.set(A_STOP_CHAT, "lap over");
        chat("[SBU] lap begins");
        chat("not yet");
        assertEquals("idle", value("a_state"));
        chat("The LAP begins!");
        advance(3);
        chat("lap begins");
        assertEquals(1L, value("a_runs"));
        settings.set(A_RESTART, true);
        chat("lap begins");
        assertEquals(2L, value("a_runs"));
        advance(2);
        chat("Lap over!");
        assertEquals("chat", fields.getLast().get("source"));
        assertEquals(20L, value("a_last_tenths"));
    }

    @Test
    void profileNameAndKind() {
        profile("Apple", 1);
        settings.set(A_NAME, "Lap");
        settings.set(C_NAME, "lap");
        press(A_TOGGLE);
        advance(5);
        press(A_FINISH);
        assertEquals(50L, value("c_best_tenths"));
        settings.set(A_NAME, "Other");
        assertNull(value("a_best_tenths"));
        settings.set(A_NAME, "Lap");
        assertEquals(50L, value("a_best_tenths"));
        settings.set(A_BEST, "off");
        assertNull(value("a_best_tenths"));
        settings.set(A_BEST, "longest");
        assertNull(value("a_best_tenths"));
        settings.set(A_BEST, "fastest");
        profile("Banana", 2);
        assertNull(value("a_best_tenths"));
        profile("Apple", 1);
        assertEquals(50L, value("a_best_tenths"));
    }

    @Test
    void survivesIslandAndLobby() {
        click();
        advance(1);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        advance(1);
        game.accept(new Facts.Location("lobby1", "MAIN", "lobby", null, null));
        advance(1);
        assertEquals("running", value("a_state"));
        assertEquals(3L, value("a_seconds"));
    }

    @Test
    void disabledAndStaleActions() {
        click();
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertNull(value("a_state"));
        assertNull(value("a_runs"));
        assertFalse(game.hud().widgets().contains(Id.of("everyday.timer_a")));
        settings.set(A_TOGGLE, true);
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertFalse(settings.get(A_TOGGLE));
        assertEquals("idle", value("a_state"));
        assertEquals(0L, value("a_runs"));
        assertEquals(1, events.size());
        press(A_RESET);
    }

    @Test
    void idleCardOnlyInChatAndInvalidHint() {
        for (String letter : List.of("a", "b", "c")) {
            Id id = Id.of("everyday.timer_" + letter);
            assertTrue(game.hud().widgets().contains(id));
            assertTrue(game.hud().previewSize(id).width() > 0);
            assertTrue(game.hud().previewSize(id).height() > 0);
        }
        settings.set(A_START_ON, "broken id");
        game.services().triggers().fire(Id.of("broken"), Map.of());
        advance(1);
        assertEquals("idle", value("a_state"));
        assertEquals(Element.EMPTY, content(A, game.session().values()));
        Element open = content(A, new ValueReader() {
            @Override
            public <T> Optional<T> get(ValueKey<T> key) {
                if (key.equals(HudWidget.CHAT_OPEN) || key.equals(HudWidget.HOVERED)) {
                    return Optional.of(key.type().cast(true));
                }
                return game.session().values().get(key);
            }
        });
        assertTrue(open.toString().contains("No event is called"));
        assertTrue(open.toString().contains("double-click: reset"));
    }

    private String type(String text) {
        return game.services().modCommands().run("timer" + (text.isEmpty() ? "" : " " + text)).text();
    }

    @Test
    void typedCommandsRunTheSlots() {
        assertEquals("Timer A ready · Timer B ready · Timer C ready · start one with /sbu timer 4m", type(""));
        assertEquals("Timer B 4:00", type("4m"));
        assertEquals("countdown", settings.get(B_MODE));
        assertEquals(240, settings.get(B_SECONDS));
        assertEquals("command", fields.getLast().get("source"));
        advance(30);
        assertEquals("Timer B 3:30 (paused)", type("pause"));
        assertEquals("Timer B 3:30", type("pause"));
        assertEquals("Timer B 1:30", type("start b 90s"));
        assertEquals("Timer B reset", type("reset"));
        assertEquals("No timer is running. Start one: /sbu timer 5m", type("pause"));
        assertEquals("Timer A is not running", type("pause a"));
        assertEquals("idle", value("a_state"));
    }

    @Test
    void namesWithSpacesAndLengthsInTheirName() {
        settings.set(A_NAME, "Gem run");
        settings.set(C_NAME, "5m");
        assertEquals("Gem run 0:00", type("start gem run"));
        advance(12);
        assertEquals("Gem run is already running", type("start gem run"));
        assertEquals("", type("finish gem run"));
        assertEquals(120L, value("a_last_tenths"));
        assertEquals("5m 0:00", type("start 5m"));
        assertEquals("stopwatch", settings.get(C_MODE));
        assertEquals("Gem run 1:00", type("start gem run 1:00"));
        assertEquals("countdown", settings.get(A_MODE));
        assertEquals("Which timer? Add a, b, c or its name", type("reset"));
    }

    @Test
    void aBusyCountdownIsNeverTakenOver() {
        type("4m");
        assertEquals("No free countdown. Name one: /sbu timer start a 2m", type("2m"));
        assertEquals("Timer B 4:00 · ", type("").replaceAll(".*(Timer B 4:00 · ).*", "$1"));
        assertTrue(type("start nope").startsWith("No timer called \"nope\""));
        assertEquals("A timer runs from 1s to 24h", type("25h"));
    }

    @Test
    void theWordFollowsTheFeature() {
        assertTrue(game.services().modCommands().suggest("timer start").contains("timer start a"));
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertEquals("everyday.timers is off. Turn it on in /sbu settings everyday.timers", type("4m"));
        assertEquals(List.of(), game.services().modCommands().suggest("timer "));
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals("Timer B 4:00", type("4m"));
    }

    private void connect() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
    }

    @Test
    void survivesTheNewConnectionOnAWarp() {
        click();
        advance(5);
        game.accept(new Facts.Connection(true));
        now = now.plusSeconds(2);
        connect();
        assertEquals("running", value("a_state"));
        advance(1);
        assertEquals(8L, value("a_seconds"));
        assertEquals(1L, value("a_runs"));
        press(A_FINISH);
        assertEquals(80L, value("a_last_tenths"));
        connect();
        assertEquals(80L, value("a_last_tenths"));
    }

    @Test
    void anotherVisitStartsFresh() {
        click();
        advance(5);
        game.accept(new Facts.Connection(false));
        now = now.plusSeconds(61);
        connect();
        assertEquals("idle", value("a_state"));
        assertEquals(0L, value("a_runs"));
    }

    @Test
    void lapsOfAStopwatch() {
        assertEquals("No stopwatch is running. Start one: /sbu timer start", type("lap"));
        type("start a");
        advance(10);
        assertEquals("", type("lap"));
        assertEquals("Lap 1  0:10.0", lines.getLast());
        assertEquals("", type("lap"), "a lap takes time");
        advance(8);
        type("lap a");
        assertEquals("Lap 2  0:08.0  −0:02.0", lines.getLast());
        assertEquals(Map.of("slot", "a", "name", "Timer A", "source", "command", "lap", 2L, "tenths", 80L,
                "total_tenths", 180L, "best", true), fields.getLast());
        settings.set(A_LAP_ON, "timers.zero");
        type("start b 1s");
        advance(5);
        game.ticks(2);
        assertEquals("trigger", fields.getLast().get("source"));
        assertEquals(3L, fields.getLast().get("lap"));
        advance(1);
        assertEquals("", type("finish a"));
        String told = game.alerts().stream().filter(l -> l.contains("laps")).findFirst().orElseThrow();
        assertEquals("chat [SBU] Timer A 0:24.0 · 4 laps · fastest 0:01.0 · average 0:06.0", told);
        assertTrue(type("lap b").contains("counts down"));
        type("start a");
        advance(3);
        type("finish a");
        assertEquals(1, game.alerts().stream().filter(l -> l.contains("laps")).count(), "the next run starts without laps");
    }

    @Test
    void twoTimersThatLapEachOtherStopThere() {
        settings.set(A_LAP_ON, "timers.lap");
        settings.set(B_LAP_ON, "timers.lap");
        settings.set(B_MODE, "stopwatch");
        type("start a");
        type("start b");
        advance(5);
        type("lap a");
        for (int i = 0; i < 20; i++) {
            advance(1);
            game.ticks(2);
        }
        assertEquals(List.of("a", "b"), fields.stream().filter(f -> f.containsKey("total_tenths")).map(f -> f.get("slot")).toList());
    }

    @Test
    void lapsSurviveAWarp() {
        type("start a");
        advance(10);
        type("lap");
        connect();
        advance(5);
        type("lap");
        assertEquals("Lap 2  0:05.0  −0:05.0", lines.getLast());
    }
}
