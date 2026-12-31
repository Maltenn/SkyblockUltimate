package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.SafariRuns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafariRunsTest {
    private static final String PROFILE = "11111111-1111-1111-1111-111111111111";
    private static final String OTHER = "22222222-2222-2222-2222-222222222222";
    private static final String MINE = "CAPTURE! You caught a Strongarm and gained 2x Strongarm Shard!";
    private static final String THEIRS = "LOOT SHARE! You received an Areita Shard from Finch catching an Areita!";
    @TempDir Path folder;
    private long now = 1_000_000;
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> ended = new ArrayList<>();

    @BeforeEach void start() {
        launch();
        warp("mini1B", "foraging_3", PROFILE);
    }

    private void launch() {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> Set.of(Id.of("foraging.safari_runs"), Id.of("foraging.shards"))
                        .contains(f.id())).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("foraging.safari_ended"), ended::add);
        game.prices().bazaar("SHARD_STRONGARM", 6_000, 5_000).bazaar("SHARD_AREITA", 4_000, 3_000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server, String mode, String profile) {
        game.warp(server, mode, "Apple", profile);
        game.ticks(20);
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void pass(long seconds) {
        now += seconds * 1000;
        game.ticks(20);
    }

    private String history() { return game.services().modCommands().run("safari").text(); }

    private List<String> lines() { return game.said().stream().filter(line -> line.contains("Safari: ")).toList(); }

    @Test void aVisitFromTheGateToTheLine() {
        assertTrue(values.get(SafariVisitCard.KEY).isEmpty());
        warp("mini2B", "safari", PROFILE);
        chat(MINE);
        chat(MINE);
        chat(THEIRS);
        pass(724);
        assertEquals(2L, values.get(GROUP_KINDS).orElseThrow());
        assertEquals(724L, values.get(SECONDS).orElseThrow());
        assertEquals(23_000L, values.get(COINS).orElseThrow());
        String card = SafariVisitCard.render(values).toString();
        assertTrue(card.contains("2 kinds") && card.contains("Caught by you") && card.contains("1/9") && card.contains("12m 4s"), card);
        assertTrue(ended.isEmpty());

        now += 5_000;
        warp("mini3B", "foraging_3", PROFILE);
        assertEquals(List.of(Map.of("kinds", 2L, "own", 1L, "seconds", 724L, "value", 23_000L)), ended);
        assertEquals(1, lines().size());
        assertTrue(lines().getFirst().contains("Safari: 2 kinds (1 yours) in 12m 4s, shards worth 23k"), lines().getFirst());
        assertTrue(values.get(SafariVisitCard.KEY).isEmpty());
        assertEquals(1L, values.get(VISITS).orElseThrow());
        assertEquals("Safari visits: 1 · about 2 kinds each\nJust now: 2 kinds (1 yours) in 12m 4s, shards worth 23k\nFinch caught Areita", history());
    }

    @Test void aShortLookSaysNothing() {
        warp("mini2B", "safari", PROFILE);
        chat(MINE);
        pass(13);
        warp("mini3B", "foraging_3", PROFILE);
        assertEquals(List.of(), lines());
        assertEquals(1L, values.get(VISITS).orElseThrow());
    }

    /** The shard tracker is another feature: without it the visits still count, and nothing of it shows. */
    @Test void aVisitCountsWithTheShardTrackerOff() {
        game.kernel().settings().set(Setting.toggle("foraging.shards.enabled", true), false);
        game.kernel().features().refresh();
        warp("mini2B", "safari", PROFILE);
        chat(MINE);
        chat("You caught x2 Strongarm Shards!");
        chat(THEIRS);
        pass(60);
        assertEquals(2L, values.get(GROUP_KINDS).orElseThrow());
        assertEquals(13_000L, values.get(COINS).orElseThrow());
        assertTrue(values.get(ShardCard.KEY).isEmpty());
        assertTrue(values.get(ShardTracker.SESSION).isEmpty());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_shards"));
        assertEquals(0, tracker.total("all"));
        assertEquals(List.of(), game.alerts());
        warp("mini3B", "foraging_3", PROFILE);
        assertEquals(List.of(Map.of("kinds", 2L, "own", 1L, "seconds", 60L, "value", 13_000L)), ended);
    }

    /** One catch is told once, also right after the tracker goes off and comes back. */
    @Test void aCatchIsToldOnceByWhoeverIsOn() {
        var gains = new ArrayList<Map<String, Object>>();
        var sent = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.shard_gained"), gains::add);
        game.services().triggers().listen(Id.of("foraging.shard_sent"), sent::add);
        var on = Setting.toggle("foraging.shards.enabled", true);
        for (boolean tracked : new boolean[] {true, false, true}) {
            game.kernel().settings().set(on, tracked);
            game.kernel().features().refresh();
            gains.clear();
            sent.clear();
            chat(THEIRS);
            chat("You sent a Cinderbat Shard to your Hunting Box.");
            assertEquals(1, gains.size(), "tracker on: " + tracked);
            assertEquals(1, sent.size(), "tracker on: " + tracked);
            assertEquals("Finch", gains.getFirst().get("by"));
            assertEquals(3_000L, gains.getFirst().get("value"));
            assertEquals(false, tracked && gains.getFirst().get("total").equals(0L));
        }
    }

    @Test void shardsElsewhereAndEmptyVisitsAreNoVisit() {
        chat(THEIRS);
        warp("mini2B", "safari", PROFILE);
        pass(30);
        chat("You caught x2 Cinderbat Shards!");
        warp("mini3B", "hub", PROFILE);
        assertTrue(ended.isEmpty());
        assertTrue(lines().isEmpty());
        assertTrue(history().startsWith("No Safari visit yet"));
    }

    @Test void anotherServerIsAnotherVisitAndAReconnectIsNot() {
        warp("mini2B", "safari", PROFILE);
        chat(MINE);
        pass(60);
        warp("mini2B", "safari", PROFILE);
        chat(THEIRS);
        assertEquals(2L, values.get(GROUP_KINDS).orElseThrow());
        assertTrue(ended.isEmpty());
        warp("mini4B", "safari", PROFILE);
        assertEquals(1, ended.size());
        assertEquals(0L, values.get(GROUP_KINDS).orElseThrow());
    }

    @Test void aClosedGameEndsTheVisitWithoutALine() {
        warp("mini2B", "safari", PROFILE);
        chat(MINE);
        game.services().flush();
        now += 3_600_000;
        launch();
        warp("mini9B", "hub", PROFILE);
        assertEquals(1, ended.size());
        assertTrue(lines().isEmpty());
        assertTrue(history().contains("1h ago: 1 kind in 0s, shards worth 10k"), history());
    }

    @Test void profilesKeepTheirOwnVisits() {
        warp("mini2B", "safari", PROFILE);
        chat(MINE);
        warp("mini3B", "hub", OTHER);
        assertTrue(ended.isEmpty());
        assertEquals(0L, values.get(VISITS).orElseThrow());
        warp("mini4B", "hub", PROFILE);
        assertEquals(1, ended.size());
        assertEquals(1L, values.get(VISITS).orElseThrow());
    }

    @Test void theLineCanBeOff() {
        game.kernel().services().get(Settings.class).set(SUMMARY, false);
        warp("mini2B", "safari", PROFILE);
        chat(MINE);
        warp("mini3B", "hub", PROFILE);
        assertEquals(1, ended.size());
        assertTrue(lines().isEmpty());
    }

    @Test void theLogKeepsThirtyAndNamesWhatNeverCame() {
        var log = new SafariLog();
        for (int i = 0; i < 35; i++) log.add(SafariVisit.begin(i).caught("Wumpa", true, -1, "").caught("Foxtrot", false, 10, ""));
        assertEquals(SafariLog.KEPT, log.visits().size());
        assertEquals(log.visits(), SafariLog.decode(log.encode()).visits());
        String text = log.text(35, 100);
        assertTrue(text.startsWith("Safari visits: 35 · about 2 kinds each"), text);
        assertTrue(text.endsWith("Not caught in the last 30 visits: Doomspiral, Macaw, Gemzie, Billygoat, Chuckwalla, Fluffling and 29 more"), text);
        assertTrue(SafariLog.decode("damaged\n1|0|0||\nx|2|3||\n5|9|-7|Foxtrot|").visits()
                .equals(List.of(new SafariVisit(5, 9, -1, Set.of("Foxtrot"), Set.of()))));
        assertFalse(SafariVisitCard.render(SafariVisitCard.widget().previewReader()).toString().isEmpty());
    }

    @Test void whoCaughtWhatSurvivesAWarpAndAClosedGame() {
        warp("mini2B", "safari", PROFILE);
        chat("LOOT SHARE! You received an Areita Shard from Finch catching an Areita!");
        warp("mini2B", "safari", PROFILE);
        chat("LOOT SHARE! You received a Gazer Shard for assisting Finch!");
        chat("LOOT SHARE! You received 2x Tepid Shard from Moss catching a Tepid!");
        String card = SafariVisitCard.render(values).toString();
        assertTrue(card.indexOf("Finch") > 0 && card.indexOf("Finch") < card.indexOf("Moss"), card);
        game.services().flush();
        launch();
        warp("mini9B", "hub", PROFILE);
        assertTrue(history().endsWith("\nFinch caught Areita, Gazer\nMoss caught Tepid"), history());
    }

    @Test void visitsWithoutNamesAreReadAsBefore() {
        var old = SafariVisit.decode("1000|2000|-1|Areita|Tepid").orElseThrow();
        assertEquals(List.of(), old.players());
        assertEquals("1000|2000|-1|Areita|Tepid", old.encode());
        var named = old.caught("Gazer", false, 5, "Finch");
        assertEquals(named, SafariVisit.decode(named.encode()).orElseThrow());
    }
}
