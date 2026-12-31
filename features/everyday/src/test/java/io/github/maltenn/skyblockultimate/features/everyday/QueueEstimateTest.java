package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.QueueEstimate.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class QueueEstimateTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> starts = new ArrayList<>(), ends = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(line -> lines.add(line.toString())));
        game.services().triggers().listen(Id.of("everyday.queue_started"), starts::add);
        game.services().triggers().listen(Id.of("everyday.queue_done"), ends::add);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void hello() { game.accept(new Facts.HypixelHello("PRODUCTION")); }
    private void place(int n) { game.accept(new Facts.Title(GameText.of("You are #" + n + " in the queue!"), true)); }
    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void warp(String mode) {
        game.warp("mini1", mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private Element card() {
        var widget = game.hud().widget(Id.of("everyday.queue"));
        var content = widget.content().apply(values);
        assertEquals(content != Element.EMPTY, widget.happening().test(values));
        return content;
    }

    private void empty() {
        assertSame(Element.EMPTY, card());
        for (var key : List.of(POSITION, ETA, SPEED, WAITED)) assertTrue(values.get(key).isEmpty());
    }

    private void queue() {
        hello();
        place(40);
        advance(10);
        place(39);
        assertSame(Element.EMPTY, card());
        game.accept(new Facts.Title(GameText.of("Welcome"), false));
        advance(10);
        place(38);
    }

    @Test void estimateAndSingleArrivalAcrossWarps() {
        queue();
        assertEquals(380L, values.get(ETA).orElseThrow());
        assertEquals(6.0, values.get(SPEED).orElseThrow());
        assertTrue(card().toString().contains("~6m"));
        assertTrue(card().toString().contains("6 places/min"));
        assertTrue(card().toString().contains("<1m"));
        advance(10);
        assertEquals(370L, values.get(ETA).orElseThrow());
        warp("hub");
        empty();
        warp("dynamic");
        advance(6);
        empty();
        assertEquals(List.of(Map.of("position", 40L)), starts);
        assertEquals(List.of(Map.of("first_position", 40L, "waited", 30L)), ends);
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().contains("You're in · waited <1m"));
        assertEquals(List.of("sound BELL"), game.alerts());
    }

    @Test void longWaitAndRepeatedUpdates() {
        hello();
        var positions = new ArrayList<Long>();
        values.observe(POSITION, v -> v.ifPresent(positions::add));
        place(422);
        advance(10);
        place(421);
        advance(10);
        place(420);
        assertTrue(card().toString().contains("~1h 10m"));
        advance(5);
        place(420);
        assertEquals(List.of(422L, 421L, 420L), positions);
        advance(20);
        assertTrue(values.get(ETA).orElseThrow() > 4200);
    }

    @Test void lobbyNeedsRestartAndFiveSeconds() {
        queue();
        advance(40);
        game.accept(new Facts.Connection(true)).accept(new Facts.Location("lobby1", null, null, null, null));
        advance(4);
        assertTrue(ends.isEmpty());
        advance(1);
        assertEquals(1, ends.size());
        assertTrue(lines.getFirst().contains("waited 1m"));
        assertEquals(List.of("sound BELL"), game.alerts());
        empty();
    }

    @Test void resumedWaitRetainsSpeedAndStart() {
        queue();
        game.accept(new Facts.Connection(true));
        advance(6);
        hello();
        place(38);
        advance(6);
        assertEquals(32L, values.get(WAITED).orElseThrow());
        assertEquals(368L, values.get(ETA).orElseThrow());
        assertEquals(1, starts.size());
        assertTrue(ends.isEmpty());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertEquals(1, ends.size());
        empty();
    }

    @Test void noNetworkOrNoQueueStaysQuiet() {
        place(40);
        game.accept(new Facts.Connection(true));
        hello();
        advance(10);
        empty();
        assertTrue(starts.isEmpty() && ends.isEmpty() && lines.isEmpty() && game.alerts().isEmpty());
    }

    @Test void alphaTitleAndSoundOnly() {
        game.accept(new Facts.HypixelHello("ALPHA"));
        game.kernel().settings().set(LINE, false);
        game.accept(new Facts.Title(GameText.of(" You are #1,204 in the queue! "), false));
        assertEquals(1204L, values.get(POSITION).orElseThrow());
        advance(30);
        warp("hub");
        assertTrue(lines.isEmpty());
        assertEquals(List.of("sound BELL"), game.alerts());
    }

    @Test void cardAndSoundOffKeepValuesAndLine() {
        queue();
        game.kernel().settings().set(CARD, false);
        game.kernel().settings().set(SOUND, false);
        game.kernel().settings().set(MIN_WAIT, 0L);
        assertSame(Element.EMPTY, card());
        assertEquals(380L, values.get(ETA).orElseThrow());
        warp("hub");
        assertEquals(1, lines.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void shortWaitOnlyFiresTrigger() {
        queue();
        advance(9);
        warp("hub");
        assertEquals(1, ends.size());
        assertTrue(lines.isEmpty() && game.alerts().isEmpty());
    }

    @Test void timeoutForgetsWithoutArrival() {
        queue();
        advance(120);
        empty();
        warp("hub");
        assertTrue(lines.isEmpty() && ends.isEmpty() && game.alerts().isEmpty());
    }

    @Test void disableForgetsWait() {
        queue();
        for (boolean enabled : new boolean[]{false, true}) {
            game.kernel().settings().set(ENABLED, enabled);
            game.kernel().features().refresh();
        }
        advance(12);
        warp("hub");
        empty();
        assertTrue(lines.isEmpty() && ends.isEmpty() && game.alerts().isEmpty());
    }
}
