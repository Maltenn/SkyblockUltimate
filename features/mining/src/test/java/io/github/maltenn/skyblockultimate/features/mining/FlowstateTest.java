package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FlowstateTest {
    private static final String STONE = "minecraft:stone";
    private static final String A = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String B = "691d6a3b-23ea-4541-80b5-771facc73b17";
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Tracker tracker;
    private ValuePublisher<SkyblockItem> held;
    private long now;
    private boolean available = true;
    private Set<String> watched = Set.of();

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().value().equals("mining.flowstate")).toList())).showNotices();
        values = game.kernel().services().get(Values.class);
        tracker = game.services().trackers().tracker(Id.of("mining.flowstate"));
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return available; }
            public Subscription watch(Set<String> ids) {
                watched = ids;
                return () -> watched = Set.of();
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crystal_hollows");
        held = values.publish(SkyblockValues.HELD_ITEM);
        profile("Banana", A);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, String id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: " + id);
    }

    private void tool(int level) {
        held.set(new SkyblockItem("DRILL", Optional.empty(), "Drill", List.of(), 1, Optional.empty(), "DRILL",
                false, Optional.empty(), 0, 0, false, level == 0 ? Map.of() : Map.of("ultimate_flowstate", level),
                Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    private void mine(int x) {
        game.kernel().events().post(new BlockBroken(STONE, new Vec3(x, 0, 0), 777));
    }

    private void change(int x) {
        game.kernel().events().post(new BlockChanged(STONE, "minecraft:air", new Vec3(x, 0, 0), 999));
    }

    private void advance(long millis) {
        now += millis;
        game.ticks(2);
    }

    private <T> T get(ValueKey<T> key) { return values.get(key).orElseThrow(); }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.kernel().services().get(Triggers.class).listen(Id.of("mining.flowstate_" + suffix), events::add);
        return events;
    }

    @Test
    void toolAndIslandScope() {
        tool(0);
        mine(5);
        tool(11);
        mine(1);
        assertTrue(watched.isEmpty());
        tool(2);
        assertTrue(watched.contains(STONE));
        assertFalse(watched.contains("minecraft:end_stone"));
        game.kernel().events().post(new BlockBroken("minecraft:dirt", new Vec3(0, 5, 0), 123));
        assertTrue(values.get(Flowstate.STREAK).isEmpty());
        mine(0);
        assertEquals(2L, get(Flowstate.BONUS));
        held.clear();
        mine(1);
        change(2);
        chat("Your Pickobulus destroyed 140 blocks!");
        advance(2600);
        assertEquals(74L, get(Flowstate.LEFT));
        assertTrue(values.get(Flowstate.LEVEL).isEmpty());
        tool(3);
        assertEquals(3L, get(Flowstate.BONUS));
        assertTrue(MiningTest.plain(get(Flowstate.CARD).render(false)).contains("7.4s"));
        game.kernel().settings().set(Flowstate.HUD, false);
        assertTrue(values.get(Flowstate.CARD).isEmpty());
        game.kernel().settings().set(Flowstate.HUD, true);
        assertTrue(values.get(Flowstate.CARD).isPresent());
        island("hub");
        assertTrue(watched.isEmpty());
        assertTrue(values.get(Flowstate.STREAK).isEmpty());
        assertTrue(values.get(Flowstate.CARD).isEmpty());
        assertTrue(values.get(Flowstate.BEST).isEmpty());
        assertEquals("1", tracker.label("best_spread").orElseThrow());
    }

    @Test
    void nearbyChangesCannotKeepItAlive() {
        tool(1);
        mine(0);
        change(1);
        advance(501);
        change(2);
        assertEquals(2L, get(Flowstate.STREAK));
        advance(9499);
        change(3);
        assertTrue(values.get(Flowstate.STREAK).isEmpty());
    }

    @Test
    void oncePerPauseEvenWithAlertsOff() {
        var warnings = listen("ending");
        tool(1);
        chat("Your Pickobulus destroyed 50 blocks!");
        game.kernel().settings().set(Flowstate.SOUND, true);
        advance(7000);
        assertEquals("Flowstate ends in 3s", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertTrue(game.alerts().contains("sound WARNING"));
        advance(1000);
        assertEquals(1, warnings.size());
        mine(1);
        game.kernel().settings().set(Flowstate.WARN, false);
        advance(7000);
        assertEquals(Map.of("blocks", 51L, "seconds_left", 3L), warnings.getLast());
        assertEquals(2, warnings.size());
        assertEquals(1, game.alerts().size());
    }

    @Test
    void abilityAndModeBests() {
        var max = listen("maxed");
        var ends = listen("ended");
        tool(3);
        mine(0);
        chat("You used your Pickobulus Pickaxe Ability!");
        change(1);
        chat("Your Pickobulus destroyed 199 blocks!");
        assertEquals(200L, get(Flowstate.STREAK));
        change(2);
        assertEquals(201L, get(Flowstate.BEST));
        assertEquals(600L, get(Flowstate.BONUS));
        assertEquals(List.of(Map.of("seconds", 0L, "level", 3L)), max);
        game.kernel().settings().set(Flowstate.COUNT_SPREAD, false);
        assertEquals(Map.of("blocks", 201L, "seconds", 0L, "best", true, "maxed", true), ends.getFirst());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        assertEquals(0L, get(Flowstate.BEST));
        assertTrue(watched.isEmpty());
        mine(1);
        change(2);
        chat("Your Pickobulus destroyed 140 blocks!");
        assertEquals(1L, get(Flowstate.STREAK));
        game.kernel().settings().set(Flowstate.COUNT_SPREAD, true);
        assertEquals("1", tracker.label("best_direct").orElseThrow());
        assertEquals(201L, get(Flowstate.BEST));
        chat("Your Pickobulus destroyed 202 blocks!");
        advance(10000);
        assertEquals("Best Flowstate streak · 202 blocks", values.get(Id.of("sbu.alert.line")).orElseThrow());
    }

    @Test
    void oldProfileSavedBeforeNewOneAndSurvivesRestart() {
        tool(1);
        mine(0);
        mine(1);
        profile("Apple", B);
        assertTrue(values.get(Flowstate.STREAK).isEmpty());
        assertEquals(0L, get(Flowstate.BEST));
        assertTrue(tracker.label("best_spread").isEmpty());
        game.services().trackers().flush();
        healthy();
        start();
        assertEquals(2L, get(Flowstate.BEST));
        assertEquals("2", tracker.label("best_spread").orElseThrow());
    }

    @Test
    void bareIdReplacementNeverWritesOldBestToNewProfile() {
        tool(1);
        mine(0);
        chat("Profile ID: " + B);
        assertTrue(tracker.label("best_spread").isEmpty());
        chat("Profile ID: " + A);
        assertEquals("1", tracker.label("best_spread").orElseThrow());
    }

    @Test
    void nameToIdGapCannotOverwritePreviousProfile() {
        tool(1);
        mine(0);
        chat("You are playing on profile: Apple");
        mine(1);
        mine(2);
        advance(10000);
        assertEquals("1", tracker.label("best_spread").orElseThrow());
        chat("Profile ID: " + B);
        assertEquals(0L, get(Flowstate.BEST));
    }

    @Test
    void missingAbilityResultTimesOutAndTimerPublishesOnTicks() {
        tool(1);
        var times = new ArrayList<Long>();
        values.observe(Flowstate.LEFT, v -> v.ifPresent(times::add));
        mine(0);
        chat("You used your Pickobulus Pickaxe Ability!");
        advance(4900);
        mine(1);
        change(2);
        assertEquals(2L, get(Flowstate.STREAK));
        assertEquals(List.of(100L, 51L), times);
        advance(100);
        change(2);
        assertEquals(3L, get(Flowstate.STREAK));
        advance(0);
        assertEquals(List.of(100L, 51L, 99L), times);
        island("combat_3");
        assertTrue(values.get(Flowstate.STREAK).isEmpty());
        assertTrue(watched.contains("minecraft:end_stone"));
        assertFalse(watched.contains(STONE));
    }

    @Test
    void damagedRecordAndMissingChangeFeed() {
        for (String bad : List.of("-1", "10000001", "1.1", "overflow")) {
            tracker.setLabel("best_direct", bad);
            game.kernel().settings().set(Flowstate.COUNT_SPREAD, false);
            assertEquals(0L, get(Flowstate.BEST));
            game.kernel().settings().set(Flowstate.COUNT_SPREAD, true);
        }
        available = false;
        tool(1);
        mine(0);
        change(1);
        assertEquals(1L, get(Flowstate.STREAK));
        assertTrue(MiningTest.plain(get(Flowstate.CARD).render(true)).contains("Only blocks you break"));
        advance(9000);
        mine(2);
        advance(1000);
        assertEquals("2", tracker.label("best_spread").orElseThrow());
        advance(9000);
        assertTrue(values.get(Flowstate.LEFT).isEmpty());
    }

    private void serverMine(int x) { ServerMining.own(game, STONE, new Vec3(x, 0, 0), now); }

    private void serverGone(int x) { ServerMining.gone(game, STONE, new Vec3(x, 0, 0), now); }

    @Test
    void serverBreaksCountWithTheSpreadThatCameFirst() {
        tool(2);
        serverGone(0);
        serverGone(1);
        assertTrue(values.get(Flowstate.STREAK).isEmpty());
        serverMine(2);
        assertEquals(3L, get(Flowstate.STREAK));
        advance(8_000);
        serverMine(3);
        assertEquals(4L, get(Flowstate.STREAK));
        advance(100);
        assertEquals(99L, get(Flowstate.LEFT));
    }

    @Test
    void anotherPlayersBlocksStartNoStreak() {
        tool(2);
        serverGone(0);
        advance(400);
        serverGone(1);
        assertTrue(values.get(Flowstate.STREAK).isEmpty());
        serverMine(20);
        assertEquals(1L, get(Flowstate.STREAK));
        advance(9_000);
        serverGone(21);
        assertEquals(1L, get(Flowstate.STREAK));
        assertEquals(10L, get(Flowstate.LEFT));
    }

    @Test
    void aPredictedBreakTheServerConfirmsCountsOnce() {
        tool(2);
        var at = new Vec3(0, 0, 0);
        game.kernel().events().post(new BlockBroken(STONE, at, now));
        now += 100;
        serverMine(0);
        assertEquals(1L, get(Flowstate.STREAK));
    }
}
