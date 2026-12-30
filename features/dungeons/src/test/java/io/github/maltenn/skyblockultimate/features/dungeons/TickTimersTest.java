package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TickTimers.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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

class TickTimersTest {
    private static final String GREETING = "[BOSS] Storm: Pathetic Maxor, just like expected.";
    private static final String CHARGE = "[BOSS] Storm: ENERGY HEED MY CALL!";
    private static final String DEATH = "[BOSS] Storm: I should have known that I stood no chance.";
    private static final String GOLD = "[BOSS] Goldor: Who dares trespass into my domain?";
    private static final String INTRO = "[BOSS] Necron: Finally, I heard so much about you. The Eye likes you very much.";
    private static final String LATE = "[BOSS] Necron: You went further than any human before, congratulations.";
    private static final String DROP = "[BOSS] Necron: I'm afraid, your journey ends now.";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now, world, count;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var id = Id.of("dungeons.tick_timers");
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(id)).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        floor("F7");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"))));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private List<Map<String, Object>> listen(String event) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.tick_" + event), events::add);
        return events;
    }

    private void advance(long millis) {
        now += millis;
        game.ticks(1);
    }

    private void network(int rate) {
        now += 1000;
        world += rate;
        long at = now + 500000;
        game.accept(new Facts.Network(at, 1000, null, null, null, null, null, world, at, List.of(), null, 0));
        game.ticks(1);
    }

    @Test
    void entireFight() {
        var starts = listen("phase_start");
        var ends = listen("phase_end");
        var cycles = listen("cycle");
        var done = listen("countdown_done");
        network(20);
        network(20);
        chat(GREETING);
        assertEquals("storm", values.get(PHASE).orElseThrow());
        assertEquals(Map.of("phase", "storm", "estimated", false, "floor", "F7"), starts.getFirst());
        network(20);
        network(20);
        assertEquals(List.of(Map.of("phase", "storm", "index", 1L), Map.of("phase", "storm", "index", 2L)), cycles);
        chat(DEATH);
        assertEquals("goldor_start", values.get(PHASE).orElseThrow());
        assertEquals(Map.of("phase", "storm", "ticks", 40L, "real_seconds", 2.0,
                "lag", 0.0, "source", "server"), ends.getFirst());
        network(20);
        chat("[BOSS] Storm: At least my son died by your hands.");
        chat(GOLD);
        for (int i = 0; i < 3; i++) network(20);
        assertEquals("goldor", values.get(PHASE).orElseThrow());
        assertEquals(16L, values.get(COUNT).orElseThrow());
        assertEquals(60L, values.get(NEXT).orElseThrow(), "his greeting came three seconds ago");
        assertEquals(List.of("title Terminals open", "sound PING"), game.alerts());
        for (int i = 0; i < 3; i++) network(20);
        assertEquals(Map.of("phase", "goldor", "index", 2L), cycles.getLast());
        chat("The Core entrance is opening!");
        assertTrue(values.get(PHASE).isEmpty());
        assertEquals("goldor", ends.getLast().get("phase"));
        chat(INTRO);
        network(20);
        chat(LATE);
        network(20);
        assertTrue(values.get(PHASE).isEmpty(), "he is still talking");
        chat(DROP);
        assertEquals("necron_start", values.get(PHASE).orElseThrow());
        network(20);
        network(20);
        network(20);
        assertEquals(2, done.size());
        assertEquals(4, ends.size());
        assertEquals(List.of("title Terminals open", "sound PING", "title Necron starts", "sound PING"), game.alerts());
        advance(2999);
        assertNotSame(Element.EMPTY, content(values));
        advance(1);
        assertSame(Element.EMPTY, content(values));
        chat(DROP);
        assertTrue(values.get(PHASE).isEmpty());
        chat(" ☠ Defeated Necron in 6m 23s");
        assertTrue(values.get(LAG_RUN).isEmpty());
    }

    @Test
    void halfSpeedCountdownAndRunLag() {
        network(10);
        network(10);
        chat(DEATH);
        settings.set(GOLDOR_START, 100L);
        for (int i = 0; i < 5; i++) network(10);
        assertEquals(50L, values.get(NEXT).orElseThrow());
        assertEquals(2.5, values.get(LAG).orElseThrow());
        assertFalse(card().contains("Server lag"), "the end of the run says it: " + card());
        assertTrue(game.alerts().isEmpty());
        for (int i = 0; i < 5; i++) network(10);
        assertEquals("goldor", values.get(PHASE).orElseThrow());
        assertEquals(5.0, values.get(LAG_RUN).orElseThrow());
        network(10);
        assertEquals(.5, values.get(LAG).orElseThrow());
        assertFalse(card().contains("Server lag"), card());
        chat("The Core entrance is opening!");
        assertEquals(5.5, values.get(LAG_RUN).orElseThrow());
    }

    @Test
    void fallbackClientAndOptionalSounds() {
        floor("M7");
        var starts = listen("phase_start");
        settings.set(WARN_TICKS, 10L);
        settings.set(GOLDOR_WARN_SOUND, true);
        chat(GOLD);
        assertEquals(Map.of("phase", "goldor", "estimated", false, "floor", "M7"), starts.getFirst());
        assertEquals("client", values.get(SOURCE).orElseThrow());
        assertTrue(values.get(LAG).isEmpty());
        advance(2500);
        advance(100);
        assertEquals(List.of("sound PING"), game.alerts());
        advance(400);
        advance(2500);
        assertEquals(List.of("sound PING", "sound PING"), game.alerts());
        settings.set(CYCLE_SOUND, true);
        advance(500);
        assertEquals(3, game.alerts().size());
        chat(LATE);
        assertTrue(values.get(PHASE).isEmpty(), "Goldor is over even without the core line");
        chat(DROP);
        assertEquals("necron_start", starts.getLast().get("phase"));
        assertEquals(false, starts.getLast().get("estimated"));
    }

    @Test
    void hiddenCardAndSilentLine() {
        settings.set(HUD, false);
        settings.set(TITLE, false);
        settings.set(SOUND, false);
        chat(DROP);
        assertSame(Element.EMPTY, content(values));
        assertEquals(60L, values.get(NEXT).orElseThrow());
        advance(3000);
        assertEquals("Necron starts", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void wrongFloorPlayerChatAndIndividualSwitches() {
        floor("F5");
        chat(GREETING);
        assertTrue(values.get(PHASE).isEmpty());
        floor("F7");
        chat("Party > [MVP+] Bob: I should have known that I stood no chance.");
        assertTrue(values.get(PHASE).isEmpty());
        settings.set(STORM, false);
        chat(GREETING);
        assertTrue(values.get(PHASE).isEmpty());
        chat(DEATH);
        settings.set(GOLDOR, false);
        assertTrue(values.get(PHASE).isEmpty());
        settings.set(NECRON, false);
        chat(DROP);
        assertTrue(values.get(PHASE).isEmpty());
    }

    @Test
    void islandChange() {
        chat(DROP);
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "hub", null));
        cleared();
    }

    @Test
    void disableMidPhase() {
        network(20);
        chat(GREETING);
        network(20);
        chat(DEATH);
        settings.set(Setting.toggle("dungeons.tick_timers.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
    }

    @Test
    void freshSession() {
        chat(DEATH);
        network(20);
        cleared();
    }

    private void beats(int n) {
        for (int i = 0; i < n; i++) game.accept(new Facts.Heartbeat(++count, 0));
        game.ticks(1);
    }

    private String card() { return content(values).toString(); }

    @Test
    void heartbeatsMakeEveryTimerTickExact() {
        var ends = listen("phase_end");
        beats(3);
        chat(DEATH);
        assertEquals("exact", values.get(SOURCE).orElseThrow());
        now += 9000;
        beats(63);
        assertEquals(1L, values.get(NEXT).orElseThrow());
        assertTrue(card().contains("0.05s"), card());
        assertFalse(card().contains("~"), card());
        assertTrue(game.alerts().isEmpty());
        beats(1);
        assertEquals("goldor", values.get(PHASE).orElseThrow());
        assertEquals(60L, values.get(NEXT).orElseThrow());
        assertTrue(card().contains("~3.00s"), "no greeting yet: " + card());
        chat(GOLD);
        assertFalse(card().contains("~"), card());
        assertEquals("exact", ends.getFirst().get("source"));
        beats(59);
        assertEquals(0L, values.get(CYCLES).orElseThrow());
        beats(1);
        assertEquals(1L, values.get(CYCLES).orElseThrow());
        assertEquals(List.of("title Terminals open", "sound PING"), game.alerts());
    }

    @Test
    void callsTheLastPillarAfterTwoCrushes() {
        var storms = listen("storm");
        beats(3);
        chat("[BOSS] Storm: Oof");
        chat(GREETING);
        assertTrue(values.get(CRUSHED).isEmpty());
        assertFalse(card().contains("Crushed"), card());
        beats(200);
        chat("[BOSS] Storm: Oof");
        assertEquals(1L, values.get(CRUSHED).orElseThrow());
        beats(20);
        chat("[BOSS] Storm: Ouch, that hurt!");
        assertEquals(1L, values.get(CRUSHED).orElseThrow(), "the same crush");
        assertTrue(card().contains("Crushed"), card());
        assertFalse(card().contains("last pillar"), card());
        beats(200);
        chat("[BOSS] Storm: Ouch, that hurt!");
        assertEquals(2L, values.get(CRUSHED).orElseThrow());
        assertTrue(card().contains("last pillar"), card());
        assertEquals("Last pillar", values.get(io.github.maltenn.skyblockultimate.api.value.ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        settings.set(CRUSHES, false);
        assertTrue(values.get(CRUSHED).isEmpty());
        settings.set(CRUSHES, true);
        assertEquals(2, storms.stream().filter(Map.of("event", "crush")::equals).count());
        chat(DEATH);
        assertTrue(values.get(CRUSHED).isEmpty());
    }

    @Test
    void lightningAndPurplePillar() {
        var storms = listen("storm");
        beats(3);
        chat(CHARGE);
        assertTrue(values.get(PILLAR_LEFT).isEmpty(), "Storm is not up yet");
        chat(GREETING);
        assertEquals(520L, values.get(LIGHTNING_LEFT).orElseThrow());
        assertTrue(card().contains("Lightning"), card());
        assertFalse(card().contains("Purple pillar"), card());
        beats(400);
        chat("Party > [MVP+] Bob: ENERGY HEED MY CALL!");
        assertTrue(values.get(PILLAR_LEFT).isEmpty());
        chat(CHARGE);
        assertEquals(55L, values.get(PILLAR_LEFT).orElseThrow());
        assertTrue(card().contains("Purple pillar"), card());
        beats(54);
        chat("[BOSS] Storm: THUNDER LET ME BE YOUR CATALYST!");
        assertEquals(1L, values.get(PILLAR_LEFT).orElseThrow(), "only the first charge counts");
        assertTrue(game.alerts().isEmpty());
        beats(1);
        assertEquals(List.of("title Crush Storm", "sound PING"), game.alerts());
        assertTrue(values.get(PILLAR_LEFT).isEmpty());
        beats(65);
        // The one count from his greeting names no floor: if it is Master Mode's, F7 strikes five seconds later.
        assertEquals(0L, values.get(LIGHTNING_LEFT).orElseThrow());
        assertTrue(card().contains("any moment"), card());
        assertEquals(List.of(Map.of("event", "pillar"), Map.of("event", "lightning")), storms);
        beats(99);
        assertTrue(card().contains("any moment"), card());
        beats(1);
        assertTrue(values.get(LIGHTNING_LEFT).isEmpty());
        assertFalse(card().contains("Lightning"), card());
        assertEquals(2, storms.size());
        assertEquals(2, game.alerts().size());
        chat(DEATH);
        beats(100);
        assertEquals(2, storms.size());
    }

    /** Master Mode's lightning charges in half the time, and nobody has timed it from his greeting. */
    @Test
    void masterLightningCountsToTheEarliestMoment() {
        floor("M7");
        var storms = listen("storm");
        beats(3);
        chat(GREETING);
        assertEquals(420L, values.get(LIGHTNING_LEFT).orElseThrow());
        beats(420);
        assertEquals(List.of(Map.of("event", "lightning")), storms);
        assertEquals(0L, values.get(LIGHTNING_LEFT).orElseThrow());
        assertTrue(card().contains("any moment"), card());
        beats(99);
        assertTrue(card().contains("any moment"), card());
        beats(1);
        assertTrue(values.get(LIGHTNING_LEFT).isEmpty());
        assertFalse(card().contains("Lightning"), card());
        assertEquals(1, storms.size());
    }

    @Test
    void stormExtrasHaveTheirOwnSwitchesAndEndWithHim() {
        beats(1);
        settings.set(PILLAR_ALERT, false);
        settings.set(LIGHTNING, false);
        chat(GREETING);
        assertTrue(values.get(LIGHTNING_LEFT).isEmpty());
        chat(CHARGE);
        beats(20);
        assertEquals(35L, values.get(PILLAR_LEFT).orElseThrow());
        settings.set(PILLAR, false);
        assertTrue(values.get(PILLAR_LEFT).isEmpty());
        settings.set(PILLAR, true);
        beats(35);
        assertTrue(game.alerts().isEmpty());
        settings.set(LIGHTNING, true);
        assertEquals(465L, values.get(LIGHTNING_LEFT).orElseThrow());
        chat(DEATH);
        assertTrue(values.get(LIGHTNING_LEFT).isEmpty());
    }

    @Test
    void estimatesKeepTheirMark() {
        network(20);
        network(20);
        chat(GREETING);
        network(20);
        assertEquals("server", values.get(SOURCE).orElseThrow());
        assertTrue(card().contains("~1.00s"), card());
        beats(1);
        chat(GOLD);
        assertEquals("exact", values.get(SOURCE).orElseThrow());
        assertTrue(card().contains("3.00s"), card());
        assertFalse(card().contains("~"), "his greeting starts the cycle: " + card());
    }

    @Test
    void islandChangeDropsTheCountSilently() {
        beats(3);
        chat(DEATH);
        beats(60);
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "hub", null));
        beats(50);
        game.accept(new Facts.Location("m78CK", "SKYBLOCK", null, "dungeon", null));
        beats(200);
        cleared();
    }

    private void cleared() {
        advance(6000);
        for (var key : List.of(PHASE, NEXT, COUNT, SOURCE, CYCLES, LAG, LAG_RUN, LIGHTNING_LEFT, PILLAR_LEFT)) {
            assertTrue(values.get(key).isEmpty());
        }
        assertSame(Element.EMPTY, content(values));
        assertTrue(game.alerts().isEmpty());
    }
}
