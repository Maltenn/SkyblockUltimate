package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class LassoHuntTest {
    private static final SkyblockItem TOOL = new SkyblockItem("VINE_LASSO", Optional.empty(), "Lasso", List.of(),
            1, Optional.empty(), "LASSO", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
            List.of(), Optional.empty(), Map.of());
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private Tracker tracker;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.lasso"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_lasso"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "foraging_2", null));
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void toggle(boolean on) {
        settings.set(Setting.toggle("foraging.lasso.enabled", true), on);
        game.kernel().features().refresh();
    }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.lasso_" + name), events::add);
        return events;
    }

    private void read(boolean ready) {
        var entities = new ArrayList<SeenEntity>();
        entities.add(new SeenEntity(1, SeenEntity.MOB, "", 5, 64, 0, 1, 2));
        entities.add(new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv5] Cinderbat 10/10❤", 5, 66, 0, 1, 2));
        if (ready) entities.add(new SeenEntity(3, SeenEntity.NAME_TAG, "REEL!", 5, 67, 0, 1, 2));
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void bar(int id, int left) {
        assertEquals(Optional.empty(), game.services().nameTagText().edit(LassoBarTest.bar(id, left)));
    }

    private void click() {
        game.kernel().events().post(new ItemUsed(TOOL, new Vec3(0, 65, 0), new Vec3(1, 0, 0), now.toEpochMilli()));
    }

    private void hold() {
        held.set(TOOL);
        read(false);
        click();
        bar(3, 20);
        now = now.plusMillis(1000);
        bar(3, 6);
    }

    @Test void catchOnlyOnceAndRestore() {
        var reels = listen("reel");
        var catches = listen("caught");
        var attached = listen("attached");
        hold();
        assertEquals(1, attached.size());
        assertEquals("Cinderbat", values.get(LassoHunt.TARGET).orElseThrow());
        assertEquals(88L, values.get(LassoHunt.PROGRESS).orElseThrow());
        assertNotEquals(Element.EMPTY, LassoCard.render(values));
        read(true);
        read(true);
        assertTrue(values.get(LassoHunt.READY).orElseThrow());
        assertTrue(LassoCard.render(values).toString().contains("REEL"));
        assertEquals(1, reels.size());
        assertEquals(List.of("sound PING"), game.alerts());
        now = now.plusMillis(180);
        click();
        game.accept(new Facts.Chat(GameText.of("You caught a Cinderbat Shard!"), false));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(1, catches.size());
        assertEquals("chat", catches.getFirst().get("how"));
        assertEquals(180L, catches.getFirst().get("reaction_ms"));
        assertEquals(1, tracker.total("caught_cinderbat"));
        assertEquals(100.0, values.get(LassoHunt.CATCH_RATE).orElseThrow());
        assertTrue(LassoCard.render(values).toString().contains("Caught"));
        now = now.plusSeconds(3);
        game.ticks(2);
        assertEquals(Element.EMPTY, LassoCard.render(values));
        assertTrue(values.get(LassoHunt.TARGET).isEmpty());
        assertTrue(values.get(LassoHunt.READY).isEmpty());
        toggle(false);
        assertFalse(game.session().mobs().wanted());
        assertEquals(0, game.services().nameTagText().size());
        assertTrue(values.get(LassoHunt.CAUGHT_SESSION).isEmpty());
        toggle(true);
        assertEquals(1L, values.get(LassoHunt.CAUGHT_SESSION).orElseThrow());
        assertEquals(180L, values.get(LassoHunt.REACTION_AVG_MS).orElseThrow());
        assertEquals("0.3|1", tracker.label("reel_fill_vine_lasso").orElseThrow());
        read(false);
        click();
        bar(10, 20);
        assertFalse(values.get(LassoHunt.LEARNING).orElseThrow());
    }

    @Test void leadReplacesPingPerStage() {
        settings.set(LassoHunt.LEAD_MS, 300L);
        hold();
        assertEquals(List.of("sound PING"), game.alerts());
        read(true);
        click();
        bar(4, 20);
        assertEquals(2L, values.get(LassoHunt.STAGE).orElseThrow());
        read(false);
        read(true);
        assertEquals(List.of("sound PING", "sound PING"), game.alerts());
    }

    @Test void demandAndSwitchGrace() {
        assertFalse(game.session().mobs().wanted());
        assertEquals(0, game.services().nameTagText().size());
        var lost = listen("lost");
        hold();
        held.clear();
        now = now.plusSeconds(2);
        game.ticks(2);
        assertTrue(game.session().mobs().wanted());
        held.set(TOOL);
        assertEquals(1, game.services().nameTagText().size());
        held.clear();
        now = now.plusSeconds(3);
        game.ticks(2);
        assertEquals("gone", lost.getFirst().get("reason"));
        assertFalse(game.session().mobs().wanted());
        assertEquals(0, game.services().nameTagText().size());
    }

    @Test void toolkitAndCompetition() {
        settings.set(LassoHunt.LASSO_ONLY, false);
        bar(5, 19);
        assertEquals("Unknown", values.get(LassoHunt.TARGET).orElseThrow());
        bar(6, 19);
        assertTrue(values.get(LassoHunt.PROGRESS).isEmpty());
        read(true);
        assertEquals("Cinderbat", values.get(LassoHunt.TARGET).orElseThrow());
        assertTrue(values.get(LassoHunt.READY).orElseThrow());
    }

    /** One mob with the player's leash at x = 5, and blank bars at the given places. */
    private void leashed(double leash, double... bars) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i < 2; i++) {
            rows.add(new SeenEntity(1 + 10 * i, SeenEntity.MOB, "", 5 + 7 * i, 64, 0, 1, 2));
            rows.add(new SeenEntity(2 + 10 * i, SeenEntity.NAME_TAG,
                    "[Lv5] " + (i == 0 ? "Cinderbat" : "Birries") + " 10/10❤", 5 + 7 * i, 66, 0, 1, 2));
        }
        if (leash > 0) rows.add(new SeenEntity(50, SeenEntity.LEASH, "own", leash, 64, 0, 1, 1));
        for (int i = 0; i < bars.length; i++) {
            rows.add(new SeenEntity(30 + i, SeenEntity.NAME_TAG, " ".repeat(20), bars[i], 67, 0, 1, 2));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    @Test void ownLeashSettlesCompetingBars() {
        held.set(TOOL);
        leashed(0);
        click();
        bar(30, 19);
        now = now.plusMillis(100);
        bar(31, 20);
        assertTrue(values.get(LassoHunt.PROGRESS).isEmpty());
        leashed(12, 5, 12);
        assertEquals("Birries", values.get(LassoHunt.TARGET).orElseThrow());
        assertEquals(0L, values.get(LassoHunt.PROGRESS).orElseThrow());
        now = now.plusMillis(500);
        bar(31, 12);
        assertEquals(50L, values.get(LassoHunt.PROGRESS).orElseThrow());
        bar(30, 3);
        assertEquals(50L, values.get(LassoHunt.PROGRESS).orElseThrow());
        bar(32, 20);
        leashed(12, 5, 12, 13);
        bar(32, 1);
        assertEquals(50L, values.get(LassoHunt.PROGRESS).orElseThrow());
        assertEquals(1L, values.get(LassoHunt.ATTEMPTS_SESSION).orElseThrow());
    }

    @Test void foreignBarIsNeverClaimed() {
        held.set(TOOL);
        leashed(5);
        click();
        bar(31, 20);
        assertTrue(values.get(LassoHunt.PROGRESS).isEmpty());
        leashed(5, 5, 12);
        bar(31, 4);
        assertTrue(values.get(LassoHunt.PROGRESS).isEmpty());
        assertEquals(0L, values.get(LassoHunt.ATTEMPTS_SESSION).orElseThrow());
        bar(30, 20);
        now = now.plusMillis(200);
        bar(30, 12);
        leashed(5, 5, 12);
        assertEquals(50L, values.get(LassoHunt.PROGRESS).orElseThrow());
    }

    @Test void unplacedBarFallsBackToTiming() {
        held.set(TOOL);
        leashed(5);
        click();
        bar(30, 20);
        leashed(5);
        assertTrue(values.get(LassoHunt.PROGRESS).isEmpty());
        now = now.plusMillis(600);
        bar(30, 12);
        leashed(5);
        assertEquals(50L, values.get(LassoHunt.PROGRESS).orElseThrow());
    }

    @Test void earlyOnlyOnce() {
        hold();
        click();
        bar(3, 5);
        click();
        assertEquals(1L, values.get(LassoHunt.EARLY_SESSION).orElseThrow());
        assertEquals(1L, values.get(LassoHunt.ATTEMPTS_SESSION).orElseThrow());
    }

    @Test void estimatedLeadBetweenTagChangesAndNoSecondPing() {
        settings.set(LassoHunt.LEAD_MS, 100L);
        hold();
        assertTrue(game.alerts().isEmpty());
        now = now.plusMillis(50);
        game.ticks(2);
        assertEquals(List.of("sound PING"), game.alerts());
        read(true);
        game.ticks(2);
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test void islandChangeCancelsAndDisarms() {
        var lost = listen("lost");
        hold();
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertEquals("gone", lost.getFirst().get("reason"));
        assertEquals(0, game.services().nameTagText().size());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(LassoHunt.PROGRESS).isEmpty());
    }

    @Test void missingBarFallsBackToTimeAndGoneProof() {
        var catches = listen("caught");
        tracker.setLabel("reel_seconds_vine_lasso", "4.0|2");
        held.set(TOOL);
        read(false);
        click();
        now = now.plusSeconds(2);
        game.ticks(2);
        assertEquals(50L, values.get(LassoHunt.PROGRESS).orElseThrow());
        assertTrue(values.get(LassoHunt.LEARNING).orElseThrow());
        read(true);
        click();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        game.accept(new Facts.Chat(GameText.of("You caught a Cinderbat Shard!"), false));
        assertEquals(1, catches.size());
        assertEquals("gone", catches.getFirst().get("how"));
        assertTrue(tracker.label("reel_fill_vine_lasso").isEmpty());
    }

    @Test void aCatchTheGameConfirmsWasNotTooEarly() {
        var catches = listen("caught");
        hold();
        // REEL is on screen, but the name tags are read only five times a second.
        click();
        assertEquals(1L, values.get(LassoHunt.EARLY_SESSION).orElseThrow());
        now = now.plusMillis(100);
        game.accept(new Facts.Chat(GameText.of("You caught a Cinderbat Shard!"), false));
        assertEquals(1, catches.size());
        assertEquals("chat", catches.getFirst().get("how"));
        assertEquals(0L, values.get(LassoHunt.EARLY_SESSION).orElseThrow());
        assertEquals(1L, values.get(LassoHunt.CAUGHT_SESSION).orElseThrow());
        assertEquals(100.0, values.get(LassoHunt.CATCH_RATE).orElseThrow());
        assertTrue(LassoCard.render(values).toString().contains("Caught"));
        now = now.plusSeconds(3);
        game.ticks(2);
        assertEquals(Element.EMPTY, LassoCard.render(values));
    }

    @Test void anotherCatchDoesNotExcuseAnEarlyReel() {
        hold();
        click();
        game.accept(new Facts.Chat(GameText.of("You caught a Birries Shard!"), false));
        now = now.plusMillis(3100);
        game.accept(new Facts.Chat(GameText.of("You caught a Cinderbat Shard!"), false));
        assertEquals(1L, values.get(LassoHunt.EARLY_SESSION).orElseThrow());
        assertEquals(0L, values.get(LassoHunt.CAUGHT_SESSION).orElseThrow());
    }

    @Test void anEarlierEarlyReelStaysCounted() {
        hold();
        click();
        now = now.plusMillis(400);
        bar(3, 5);
        click();
        game.accept(new Facts.Chat(GameText.of("You caught a Cinderbat Shard!"), false));
        assertEquals(1L, values.get(LassoHunt.EARLY_SESSION).orElseThrow());
        assertEquals(1L, values.get(LassoHunt.CAUGHT_SESSION).orElseThrow());
    }
}
