package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HiddenJerryTest {
    private static final String BLUE = "☺ There is a Blue Jerry!";
    @TempDir Path folder;
    private Instant now = SkyblockCalendar.startOfDay(255L * 372 + 88);
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().settings().set(HiddenJerry.READY_SOUND, true);
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("jerry.")) {
                events.add(id.value());
                payloads.add(fields);
            }
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void mayor(String name) {
        var term = Term.at(now);
        var perks = name.equals("Jerry") ? List.of(new Perk("Jerrypocalypse", "")) : List.<Perk>of();
        game.election(Optional.of(new Snapshot(name, "key", perks, Optional.empty(), term.year(), now,
                List.of(), term.open(now))));
    }

    @Test
    void oneCountdownAndOneAlert() {
        assertEquals(Ui.card(Ui.row("Jerry", "Waiting", Tone.NEUTRAL)), HiddenJerry.content(values));
        chat(BLUE);
        assertEquals("cooldown", values.get(HiddenJerry.STATE).orElseThrow());
        assertEquals(360L, values.get(HiddenJerry.COOLDOWN_LEFT).orElseThrow());
        advance(4);
        chat("☺ A Blue Jerry appeared!");
        advance(164);
        assertEquals(192L, values.get(HiddenJerry.COOLDOWN_LEFT).orElseThrow());
        var detail = Ui.line("1 found this session · last Blue");
        assertEquals(Ui.card(Ui.row("Next Jerry", "in 3m 12s", Tone.NEUTRAL), Ui.meter(1 - 192f / 360, Tone.INFO),
                detail), HiddenJerry.content(values));
        advance(192);
        advance(1);
        assertEquals("ready", values.get(HiddenJerry.STATE).orElseThrow());
        assertEquals(Ui.card(Ui.row("Jerry", "Ready", Tone.SUCCESS), detail), HiddenJerry.content(values));
        assertTrue(HiddenJerry.happening(values));
        advance(119);
        assertFalse(HiddenJerry.happening(values));
        assertEquals(List.of("jerry.found", "jerry.ready"), events);
        assertEquals(Map.of("colour", "blue", "gap_seconds", -1L, "session", 1L), payloads.getFirst());
        assertEquals(Map.of("since_seconds", 360L), payloads.getLast());
        assertEquals(List.of("title Jerry ready", "sound PING"), game.alerts());
    }

    @Test
    void goldenAndLearning() {
        chat(BLUE);
        advance(300);
        chat("☺ You found a Golden Jerry!");
        assertEquals(List.of("jerry.found", "jerry.found", "jerry.golden"), events);
        assertEquals(300L, payloads.get(1).get("gap_seconds"));
        assertEquals(Map.of("session", 2L), payloads.getLast());
        assertTrue(values.get(HiddenJerry.COOLDOWN_LEARNED).orElseThrow());
        assertEquals(1L, values.get(HiddenJerry.GOLDEN).orElseThrow());
        assertEquals(List.of("title Golden Jerry!", "sound MOB"), game.alerts());
        assertEquals(Ui.card(Ui.row("Next Jerry", "in " + SkyblockCalendar.countdown(Duration.ofSeconds(300)), Tone.NEUTRAL),
                Ui.meter(0, Tone.INFO), Ui.chip("Golden", Tone.WARNING)), HiddenJerry.content(values));
        advance(60);
        assertEquals(List.of("jerry.found", "jerry.found", "jerry.golden"), events);
    }

    @Test
    void switchingAndRestartingRestoreOnlyTheRightTimer() {
        chat(BLUE);
        advance(100);
        profile("Pear", 2);
        assertEquals(0L, values.get(HiddenJerry.TOTAL).orElseThrow());
        chat("☺ Green Jerry");
        advance(60);
        profile("Apple", 1);
        assertEquals(0L, values.get(HiddenJerry.SESSION).orElseThrow());
        assertEquals(200L, values.get(HiddenJerry.COOLDOWN_LEFT).orElseThrow());
        healthy();
        game.services().trackers().flush();
        start();
        assertEquals(200L, values.get(HiddenJerry.COOLDOWN_LEFT).orElseThrow());
        assertEquals("blue", values.get(HiddenJerry.LAST_COLOUR).orElseThrow());
        healthy();
        now = now.plusSeconds(300);
        start();
        mayor("Jerry");
        advance(1);
        assertEquals("ready", values.get(HiddenJerry.STATE).orElseThrow());
        assertFalse(events.contains("jerry.ready"));
    }

    @Test
    void pendingFindBelongsToIncomingProfile() {
        chat(BLUE);
        advance(60);
        chat("You are playing on profile: Pear");
        chat("☺ Green Jerry");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertEquals(1L, values.get(HiddenJerry.SESSION).orElseThrow());
        assertEquals("green", values.get(HiddenJerry.LAST_COLOUR).orElseThrow());
        profile("Apple", 1);
        assertEquals(1L, values.get(HiddenJerry.TOTAL).orElseThrow());
        assertEquals("blue", values.get(HiddenJerry.LAST_COLOUR).orElseThrow());
    }

    @Test
    void unknownMayorOnlyShowsRecentHistoryAndNeverPings() {
        chat(BLUE);
        game.services().trackers().flush();
        healthy();
        start();
        advance(360);
        assertEquals("ready", values.get(HiddenJerry.STATE).orElseThrow());
        assertFalse(events.contains("jerry.ready"));
        advance(1440);
        assertEquals("unknown", values.get(HiddenJerry.STATE).orElseThrow());
        assertTrue(values.get(HiddenJerry.COOLDOWN_LEFT).isEmpty());
    }

    @Test
    void staleDataYieldsToChatUntilMayorChanges() {
        mayor("Cole");
        assertEquals("off", values.get(HiddenJerry.STATE).orElseThrow());
        assertEquals(Element.EMPTY, HiddenJerry.content(values));
        assertTrue(values.get(HiddenJerry.COOLDOWN_LEFT).isEmpty());
        chat(BLUE);
        assertEquals("cooldown", values.get(HiddenJerry.STATE).orElseThrow());
        mayor("Marina");
        advance(360);
        assertEquals("off", values.get(HiddenJerry.STATE).orElseThrow());
        assertEquals(List.of("jerry.found"), events);
        assertFalse(game.alerts().contains("title Jerry ready"));
    }

    /** Without mayor data the find itself is the only proof. A warp must not forget it. */
    @Test
    void aFindStillCallsReadyAfterAWarp() {
        chat(BLUE);
        advance(100);
        game.warp("mini2", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        advance(259);
        assertFalse(events.contains("jerry.ready"));
        advance(2);
        assertTrue(events.contains("jerry.ready"));
        assertEquals(List.of("title Jerry ready", "sound PING"), game.alerts());
        mayor("Paul");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        game.warp("mini3", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals("off", values.get(HiddenJerry.STATE).orElseThrow());
    }
}
