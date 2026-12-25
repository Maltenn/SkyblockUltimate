package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraCues.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraSplits.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraSplitsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private final List<Map<String, Object>> phases = new ArrayList<>(), runs = new ArrayList<>();
    private long now, world;

    @BeforeEach
    void setup() {
        var module = new GeneratedModule().modules().getFirst();
        var id = Id.of("dungeons.kuudra_splits");
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(id)).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        tracker = game.services().trackers().tracker(id);
        game.services().triggers().listen(Id.of("kuudra.split"), phases::add);
        game.services().triggers().listen(Id.of("kuudra.run_done"), runs::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "kuudra", null));
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (n == 1 ? "Banana" : "Apple")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n), false));
    }

    private void tier(int n, String... extra) {
        var lines = new ArrayList<GameText>();
        for (String line : extra) lines.add(GameText.of(line));
        lines.add(GameText.of(" ⏣ Kuudra's Hollow (T" + n + ")"));
        lines.add(GameText.of("Time Elapsed: 2m 51s"));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines));
        game.ticks(2);
    }

    private void cue(TextPattern pattern, long millis) {
        now += millis;
        game.accept(new Facts.Chat(GameText.of(pattern.examples().getFirst()), false));
    }

    private void waitFor(long millis) {
        now += millis;
        game.ticks(2);
    }

    private void network() {
        now += 1000;
        world += 18;
        long at = now + 500000;
        game.accept(new Facts.Network(at, 1000, null, null, null, null, null, world, at, List.of(), null, 0));
        game.ticks(2);
    }

    private String line() { return values.get(Id.of("sbu.alert.line")).orElseThrow().toString(); }
    private String card() { return content(values).toString(); }
    private String details() {
        return ((KuudraSplitCard) values.get(Id.of("kuudra.split_card")).orElseThrow()).render(true).toString();
    }

    @Test
    void infernalWithTicksAndExpiry() {
        tier(5);
        network();
        network();
        cue(DOWN, 0);
        assertSame(Element.EMPTY, content(values));
        assertTrue(runs.isEmpty());
        settings.set(LINES, true);
        cue(START, 0);
        assertTrue(card().contains("Kuudra T5"));
        network();
        cue(SUPPLIES, 0);
        network();
        cue(READY, 0);
        assertEquals("Build 1.00s · first", line());
        assertEquals("stun", values.get(SPLIT).orElseThrow());
        assertTrue(card().contains("Stun"));
        network();
        assertEquals(1.0, values.get(SECONDS).orElseThrow());
        assertEquals(3.0, values.get(TOTAL).orElseThrow());
        assertTrue(values.get(LAG).isPresent());
        cue(STUN, 0);
        network();
        cue(LAIR, 0);
        assertEquals("lair", values.get(SPLIT).orElseThrow());
        network();
        cue(DOWN, 0);
        cue(DOWN, 0);
        assertEquals(5, phases.size());
        assertEquals(1, runs.size());
        assertEquals(1, tracker.label("T5.history").orElseThrow().lines().count());
        assertEquals(5, runs.getFirst().get("tier"));
        assertEquals(false, runs.getFirst().get("new_best"));
        assertEquals(0, runs.getFirst().get("phase_bests"));
        assertEquals("Kuudra T5 0:05.0 · first", line());
        assertTrue(card().contains("T5 done"));
        assertTrue(details().contains("ticks"));
        assertTrue(details().contains("2m 51s"));
        assertTrue(details().contains("Lost to lag"));
        assertTrue((double) phases.getLast().get("ticks") > 0);
        settings.set(TICKS, false);
        assertFalse(details().contains("ticks"));
        waitFor(19999);
        assertTrue(card().contains("T5 done"));
        waitFor(1);
        assertSame(Element.EMPTY, content(values));
        assertEquals(5.0, values.get(LAST).orElseThrow());
        assertTrue(values.get(TOTAL).isEmpty());
    }

    private void basic(long duration) {
        cue(START, 0);
        cue(SUPPLIES, duration);
        cue(READY, duration);
        cue(DOWN, duration);
    }

    @Test
    void fasterSlowerRestartAndIsolation() {
        tier(2);
        settings.set(BEST_SOUND, true);
        basic(3000);
        assertTrue(card().contains("T2 done"));
        assertFalse(details().contains("ticks"));
        assertEquals(-1.0, phases.getFirst().get("ticks"));
        assertEquals(-1.0, runs.getFirst().get("lag"));
        assertEquals("Kuudra T2 0:09.0 · first", line());
        cue(START, 0);
        waitFor(1000);
        assertEquals(9.0, values.get(BEST).orElseThrow());
        assertEquals(9.0, values.get(SUM).orElseThrow());
        assertEquals(9.0, values.get(PACE).orElseThrow());
        assertEquals(-2.0, values.get(DELTA).orElseThrow());
        assertTrue(details().contains("Pace"));
        basic(2000);
        assertEquals("Kuudra T2 0:06.0 · −3.0s, new best", line());
        assertTrue(card().contains("New best"));
        assertEquals(3, runs.getLast().get("phase_bests"));
        assertEquals(true, phases.getLast().get("new_best"));
        assertEquals(-1.0, phases.getLast().get("delta"));
        basic(4000);
        assertEquals("Kuudra T2 0:12.0 · +6.0s vs best", line());
        assertTrue(card().contains("Supplies"));
        assertEquals(List.of("sound LEVEL_UP"), game.alerts());
        assertTrue(game.services().trackers().tracker(Id.of("dungeons.splits")).label("T2.history").isEmpty());
        tier(5);
        cue(START, 0);
        assertTrue(values.get(BEST).isEmpty());
        tier(2);
        assertTrue(values.get(SPLIT).isEmpty());
        profile(2);
        basic(1000);
        assertEquals("Kuudra T2 0:03.0 · first", line());
        game.services().trackers().flush();
        healthy();
        setup();
        tier(2);
        cue(START, 0);
        assertEquals(6.0, values.get(BEST).orElseThrow());
        profile(2);
        assertTrue(values.get(SPLIT).isEmpty());
        cue(START, 0);
        assertEquals(3.0, values.get(BEST).orElseThrow());
    }

    @Test
    void fallbackDamagedLabelAndSwitches() {
        tier(2);
        tracker.setLabel("T2.segments", "broken");
        settings.set(RESULT_SECONDS, 0L);
        settings.set(SUMMARY, false);
        settings.set(LINES, true);
        cue(START, 0);
        assertTrue(values.get(PACE).isEmpty());
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        waitFor(3000);
        game.services().triggers().fire(Id.of("combat.kuudra_phase"), Map.of("phase", "build"));
        waitFor(3000);
        assertEquals("build", values.get(SPLIT).orElseThrow());
        assertEquals(3.0, values.get(SECONDS).orElseThrow());
        settings.set(HUD, true);
        assertTrue(card().contains("Build"));
        cue(READY, 1000);
        cue(DOWN, 2000);
        assertEquals("Kill 2.00s · first", line());
        assertEquals("3000,4000,2000", tracker.label("T2.segments").orElseThrow());
        assertSame(Element.EMPTY, content(values));
        cue(START, 0);
        settings.set(Setting.toggle("dungeons.kuudra_splits.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        assertTrue(values.get(SPLIT).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        assertSame(Element.EMPTY, content(values));
    }

    @Test
    void lateTierRestartAndMissedStun() {
        cue(START, 0);
        waitFor(10000);
        tier(4);
        assertTrue(values.get(TOTAL).isEmpty());
        tier(0);
        cue(START, 0);
        cue(READY, 1000);
        tier(4);
        assertTrue(values.get(TOTAL).isEmpty());
        tier(0);
        cue(START, 0);
        waitFor(4000);
        tier(4);
        assertEquals(4.0, values.get(TOTAL).orElseThrow());
        cue(START, 1000);
        cue(SUPPLIES, 1000);
        cue(READY, 2000);
        cue(DOWN, 5000);
        assertEquals("1000,2000,0,0", tracker.label("T4.segments").orElseThrow());
        assertEquals("1000,3000,0,8000", tracker.label("T4.history").orElseThrow());
        assertEquals(-1.0, phases.getLast().get("seconds"));
    }

    @Test
    void abortOnLeavingFreshConnectionTimeoutOrKnownServerChange() {
        tier(2);
        cue(START, 0);
        network();
        assertTrue(values.get(TOTAL).isEmpty());
        cue(START, 0);
        tier(2, "12/14/26 m1A");
        tier(2);
        assertTrue(values.get(TOTAL).isPresent());
        tier(2, "12/14/26 m2A");
        assertTrue(values.get(TOTAL).isEmpty());
        cue(START, 0);
        cue(DOWN, 1800000);
        cue(START, 0);
        cue(SUPPLIES, 1000);
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        cue(DOWN, 1000);
        assertTrue(values.get(SPLIT).isEmpty());
        assertTrue(tracker.label("T2.history").isEmpty());
        assertTrue(runs.isEmpty());
    }
}
