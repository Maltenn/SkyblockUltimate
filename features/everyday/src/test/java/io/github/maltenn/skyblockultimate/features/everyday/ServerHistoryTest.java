package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.everyday.ServerHistory.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class ServerHistoryTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> joined = new ArrayList<>(), returned = new ArrayList<>();

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().settings().set(ServerHistory.NOTICE, "line");
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(line -> lines.add(line.toString())));
        game.services().triggers().listen(Id.of("server.joined"), joined::add);
        game.services().triggers().listen(Id.of("server.returned"), returned::add);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void server(String id) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + id))));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private void sample(long ticks) {
        game.accept(new Facts.Network(500, 1000, 20, 50L, 0L, null, null, ticks, 500L, null, 30, 10));
    }

    private void roundTrip(long seconds) {
        server("m12A");
        advance(6);
        assertTrue(lines.isEmpty());
        assertEquals("new", values.get(STATE).orElseThrow());
        server("m2B");
        advance(seconds);
        server("m12A");
        advance(2);
    }

    @Test void returnAndDisable() {
        roundTrip(840);
        advance(60);
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().contains("Back on m12A · left 14m ago · visit 2"), lines.toString());
        assertEquals(3, joined.size());
        assertEquals(Map.of("island", "hub", "state", "back", "away_seconds", 840L, "visits", 2L), joined.getLast());
        assertEquals(List.of(Map.of("island", "hub", "away_seconds", 840L, "visits", 2L,
                "last_stay_seconds", 6L, "restarted", false)), returned);
        assertEquals(1L, values.get(HERE).orElseThrow());
        game.kernel().settings().set(Setting.toggle("everyday.server_history.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(STATE, HERE, STAY, VISITS, AWAY, ServerCard.VIEW)) assertTrue(values.get(key).isEmpty());
    }

    @Test void staleIdAndPrivateInstances() {
        server("m12A");
        advance(2);
        island("crystal_hollows");
        advance(12);
        assertTrue(values.get(STATE).isEmpty());
        server("m2B");
        advance(2);
        server("m12A");
        advance(2);
        assertEquals("new", values.get(STATE).orElseThrow());
        for (String mode : List.of("garden", "dynamic")) {
            island(mode);
            server("m2B");
            advance(20);
            server("m12A");
            advance(20);
            assertTrue(values.get(STATE).isEmpty());
        }
        assertEquals(3, joined.size());
        assertTrue(lines.isEmpty());
    }

    @Test void silentContinuation() {
        roundTrip(9);
        assertTrue(returned.isEmpty());
        assertEquals(1L, values.get(VISITS).orElseThrow());
        assertTrue(values.get(AWAY).isEmpty());
    }

    @Test void flickerPreservesStayAndCardLimits() {
        server("m12A");
        advance(50);
        server("m2B");
        advance(1);
        server("m12A");
        advance(10);
        assertEquals(1L, values.get(HERE).orElseThrow());
        assertEquals(1L, values.get(VISITS).orElseThrow());
        assertTrue(lines.isEmpty());
        server("m2B");
        advance(5);
        server("m3C");
        advance(2);
        assertEquals(2, values.get(ServerCard.VIEW).orElseThrow().rows().size());
        game.kernel().settings().set(ROWS, 1L);
        var rows = values.get(ServerCard.VIEW).orElseThrow().rows();
        assertEquals(1, rows.size());
        assertEquals("Hub m2B", rows.getFirst().name());
    }

    @Test void beyondNoticeWindow() {
        game.kernel().settings().set(WITHIN, 1L);
        roundTrip(61);
        assertTrue(returned.isEmpty());
        assertEquals("back", values.get(STATE).orElseThrow());
    }

    @Test void offStillFires() {
        game.kernel().settings().set(NOTICE, "off");
        roundTrip(10);
        assertEquals(1, returned.size());
        assertTrue(lines.isEmpty() && game.alerts().isEmpty());
    }

    @Test void streamingHidesNoticesAndRows() {
        game.kernel().settings().set(NOTICE, "chat");
        try (var active = values.publish(io.github.maltenn.skyblockultimate.api.text.DisplayMasks.STREAMER)) {
            active.set(true);
            roundTrip(60);
            assertTrue(game.alerts().toString().contains("Back on this server"));
            assertFalse(game.alerts().toString().contains("m12A"));
            var view = values.get(ServerCard.VIEW).orElseThrow();
            assertEquals("", view.id());
            assertEquals("Hub", view.rows().getFirst().name());
        }
        assertEquals("Hub m2B", values.get(ServerCard.VIEW).orElseThrow().rows().getFirst().name());
    }

    @Test void chatAndPrivacy() {
        game.kernel().settings().set(NOTICE, "chat");
        game.kernel().settings().set(SOUND, true);
        game.kernel().settings().set(SHOW_ID, false);
        roundTrip(60);
        assertTrue(game.alerts().toString().contains("Back on this server"));
        assertTrue(game.alerts().contains("sound PING"));
        assertFalse(game.alerts().toString().contains("m12A"));
        assertTrue(lines.isEmpty());
        var view = values.get(ServerCard.VIEW).orElseThrow();
        assertEquals("", view.id());
        assertEquals("Hub", view.rows().getFirst().name());
        game.kernel().settings().set(SHOW_ID, true);
        assertEquals("Hub m2B", values.get(ServerCard.VIEW).orElseThrow().rows().getFirst().name());
    }

    @Test void restartEstimate() {
        server("m12A");
        advance(1);
        sample(5000);
        advance(1);
        server("m2B");
        advance(7200);
        server("m12A");
        advance(1);
        sample(100);
        advance(1);
        assertEquals("restarted", values.get(STATE).orElseThrow());
        assertTrue(lines.getFirst().contains("m12A again · left 2h ago · looks restarted"));
        assertEquals(true, returned.getFirst().get("restarted"));
    }

    private void restart() {
        profile(1);
        server("m12A");
        advance(5);
        game.services().flush();
        healthy();
        now = now.plusSeconds(60);
        start();
        server("m12A");
    }

    @Test void persistedAndLateProfile() {
        restart();
        advance(2);
        assertTrue(lines.isEmpty());
        profile(1);
        profile(2);
        profile(1);
        assertEquals(1, lines.size());
        assertEquals(60L, values.get(AWAY).orElseThrow());
        assertEquals(2L, values.get(VISITS).orElseThrow());
        assertEquals(1, returned.size());
    }

    @Test void persistedBeforeSettling() {
        restart();
        profile(1);
        advance(2);
        assertEquals(1, lines.size());
    }

    @Test void tooLateToNotify() {
        restart();
        advance(2);
        advance(16);
        profile(1);
        assertTrue(lines.isEmpty());
        assertEquals("back", values.get(STATE).orElseThrow());
    }

    @Test void scopeExitAndReturnWithoutProfile() {
        server("m12A");
        advance(5);
        game.accept(new Facts.Location("lobby1", "LOBBY", null, null, null));
        assertTrue(values.get(STATE).isEmpty());
        advance(20);
        island("hub");
        server("m12A");
        advance(2);
        assertEquals(1, lines.size());
    }
}
