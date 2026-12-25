package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SowdustTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "garden", "Apple", ONE);
        values = game.session().values();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void board(String line) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(line))));
    }

    private static void farm(SowdustPace pace, int seconds) {
        for (int i = 0; i < seconds; i++) pace.second(true);
    }

    @Test
    void thePaceCountsOnlyFarmedTime() {
        var pace = new SowdustPace();
        farm(pace, 500);
        pace.read(1_000_000);
        farm(pace, 30);
        pace.read(1_010_000);
        assertEquals(0, pace.perHour(), "half a minute is too short");
        farm(pace, 90);
        pace.read(1_040_000);
        assertEquals(1_200_000, pace.perHour());
        for (int i = 0; i < 600; i++) pace.second(false);
        pace.read(1_540_000);
        assertEquals(1_200_000, pace.perHour(), "a Greenhouse harvest is no farming pace");
        assertEquals(540_000, pace.gained());
        farm(pace, 60);
        pace.read(40_000);
        assertEquals(1_200_000, pace.perHour(), "an upgrade was bought");
        assertEquals(540_000, pace.gained());
        farm(pace, 120);
        pace.read(80_000);
        assertEquals(1_200_000, pace.perHour());
    }

    /** The crop stays known for a while after the last break. */
    @Test
    void theTailAfterStoppingIsNotFarming() {
        var pace = new SowdustPace();
        pace.read(0);
        farm(pace, 140);
        pace.second(false);
        pace.read(40_000);
        assertEquals(1_200_000, pace.perHour());
    }

    @Test
    void theGoalIsAnnouncedOnce() {
        List<Map<String, Object>> reached = new ArrayList<>();
        game.services().triggers().listen(Id.of("garden.sowdust_goal"), reached::add);
        game.kernel().services().get(Settings.class).set(Sowdust.GOAL, "2.5m");
        board("Sowdust: 2,400,000");
        assertEquals(100_000L, values.get(Sowdust.GOAL_LEFT).orElseThrow());
        assertTrue(values.get(Sowdust.GOAL_SECONDS).isEmpty(), "no pace yet");
        board("Sowdust: 2.4M (+120)");
        assertEquals(100_000L, values.get(Sowdust.GOAL_LEFT).orElseThrow(), "a shortened number is not a balance");
        board("Sowdust: 2,500,100");
        board("Sowdust: 2,500,300");
        assertEquals(List.of(Map.of("goal", 2_500_000L, "balance", 2_500_100L)), reached);
        assertTrue(values.get(Sowdust.GOAL_LEFT).isEmpty());
        assertEquals(100_300L, values.get(Sowdust.SESSION).orElseThrow());

        game.warp("mini2", "garden", "Apple", ONE);
        board("Sowdust: 2,500,300");
        assertEquals(1, reached.size(), "a warp is no news");
        assertEquals(100_300L, values.get(Sowdust.SESSION).orElseThrow());
    }

    @Test
    void anotherProfileStartsOver() {
        board("Sowdust: 1,000");
        board("Sowdust: 5,000");
        game.warp("mini3", "garden", "Pear", TWO);
        board("Sowdust: 900,000");
        assertTrue(values.get(Sowdust.SESSION).isEmpty());
        board("Sowdust: 900,500");
        assertEquals(500L, values.get(Sowdust.SESSION).orElseThrow());
    }

    @Test
    void anotherProfilesBalanceBeforeItsIdIsNoGain() {
        List<Map<String, Object>> reached = new ArrayList<>();
        game.services().triggers().listen(Id.of("garden.sowdust_goal"), reached::add);
        game.kernel().services().get(Settings.class).set(Sowdust.GOAL, "2.5m");
        board("Sowdust: 1,000");
        game.accept(new Facts.Connection(false));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini4", "SKYBLOCK", null, "garden", null));
        board("Sowdust: 3,000,000");
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Pear"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + TWO), false));
        assertEquals(List.of(), reached);
        assertTrue(values.get(Sowdust.SESSION).isEmpty());
        board("Sowdust: 3,000,500");
        assertEquals(500L, values.get(Sowdust.SESSION).orElseThrow());
    }

    @Test
    void rowsWaitForAPaceOrAGoal() {
        board("Sowdust: 1,000");
        List<Element> rows = new ArrayList<>();
        Sowdust.rows(values, rows);
        assertEquals(0, rows.size());
        game.kernel().services().get(Settings.class).set(Sowdust.GOAL, "5k");
        Sowdust.rows(values, rows);
        assertEquals(2, rows.size());
    }
}
