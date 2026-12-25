package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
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

class BiteAlertTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;
    private Settings settings;
    private ValuePublisher<Long> bobber;
    private ValuePublisher<Long> countdown;
    private ValuePublisher<String> liquid;
    private ValuePublisher<Boolean> bite;

    @BeforeEach
    void start(@TempDir Path folder) {
        connect(folder, new GeneratedModule().modules().getFirst());
    }

    private void connect(Path folder, ModuleDescriptor module) {
        replay = ReplayHarness.withServices(folder, () -> now, module);
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        settings.set(BiteAlert.TITLE, true);
        bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        countdown = values.publish(SkyblockValues.BITE_COUNTDOWN_TENTHS);
        liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        bite = values.publish(SkyblockValues.BITE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void cast(String type, long elapsed) {
        bobber.set(0L);
        liquid.set(type);
        bobber.set(elapsed);
    }

    private void remove(long afterMs) {
        now = now.plusMillis(afterMs);
        bobber.clear();
        liquid.clear();
        bite.clear();
        countdown.clear();
    }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        replay.services().triggers().listen(Id.of("fishing." + name), events::add);
        return events;
    }

    @Test
    void oncePerCastEvenWhenMarkerFlickers() {
        cast("water", 12);
        bite.set(true);
        bite.set(false);
        bite.set(true);
        assertEquals(List.of("title !!!", "sound PING"), replay.alerts());
        remove(200);
        replay.ticks(20); // Let the first title expire before observing an identical title.
        cast("water", 5);
        bite.set(true);
        assertEquals(List.of("title !!!", "sound PING", "title !!!", "sound PING"), replay.alerts());
    }

    @Test
    void customAndBlankTitlesWithNoSound() {
        settings.set(BiteAlert.TITLE_TEXT, "  Reel in right this second!  ");
        settings.set(BiteAlert.SOUND, "none");
        cast("water", 1);
        bite.set(true);
        remove(20);
        settings.set(BiteAlert.TITLE_TEXT, "   ");
        cast("lava", 2);
        bite.set(true);
        assertEquals(List.of("title Reel in right this secon", "title !!!"), replay.alerts());
    }

    @Test
    void lavaOverrideAndFallback() {
        settings.set(BiteAlert.TITLE, false);
        settings.set(BiteAlert.SOUND, "level_up");
        settings.set(BiteAlert.LAVA_SOUND, "rare");
        cast("lava", 20);
        bite.set(true);
        remove(100);
        settings.set(BiteAlert.LAVA_SOUND, "same");
        cast("lava", 10);
        bite.set(true);
        assertEquals(List.of("sound RARE", "sound LEVEL_UP"), replay.alerts());
    }

    @Test
    void earlyOnlyOnceAndClockStartsAtActualBite() {
        settings.set(BiteAlert.EARLY_TENTHS, 3L);
        cast("water", 10);
        countdown.set(4L);
        assertTrue(replay.alerts().isEmpty());
        countdown.set(3L);
        assertEquals(List.of("title !!!", "sound PING"), replay.alerts());
        countdown.set(2L);
        assertEquals(0L, values.get(BiteAlert.BITES).orElseThrow());
        now = now.plusMillis(300);
        countdown.clear();
        bite.set(true);
        remove(140);
        assertEquals(140L, values.get(BiteAlert.REACTION).orElseThrow());
        assertEquals(2, replay.alerts().size());
        replay.ticks(20);
        cast("water", 15);
        bite.set(true);
        assertEquals(List.of("title !!!", "sound PING", "title !!!", "sound PING"), replay.alerts());
    }

    @Test
    void timingAveragesTriggersAndOutlier() {
        var bites = listen("bite");
        var reels = listen("reeled");
        cast("lava", 25);
        bite.set(true);
        remove(312);
        assertEquals(List.of(Map.of("liquid", "lava", "wait_tenths", 25L)), bites);
        assertEquals(List.of(Map.of("liquid", "lava", "reaction_ms", 312L)), reels);
        cast("water", 15);
        bite.set(true);
        remove(368);
        assertTrue(FishingTracker.content(values::get).toString().contains("368ms · avg 340ms"));
        settings.set(BiteAlert.STATS, false);
        assertFalse(FishingTracker.content(values::get).toString().contains("Reaction"));
        cast("water", 20);
        bite.set(true);
        remove(3001);
        assertEquals(3, reels.size());
        assertEquals(3L, values.get(BiteAlert.BITES).orElseThrow());
        assertEquals(20L, values.get(BiteAlert.WAIT).orElseThrow());
        assertEquals(20L, values.get(BiteAlert.WAIT_AVG).orElseThrow());
        assertEquals(3001L, values.get(BiteAlert.REACTION).orElseThrow());
        assertEquals(340L, values.get(BiteAlert.REACTION_AVG).orElseThrow());
        assertEquals(312L, values.get(BiteAlert.BEST).orElseThrow());
    }

    private void profile(int n) {
        replay.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n), false));
    }

    @Test
    void bestFollowsProfileAndIgnoresInvalidLabels() {
        profile(1);
        var tracker = replay.services().trackers().tracker(Id.of("fishing_bites"));
        tracker.setLabel("best", "bad");
        cast("water", 30);
        bite.set(true);
        remove(250);
        assertEquals("250", tracker.label("best").orElseThrow());
        profile(2);
        assertTrue(values.get(BiteAlert.BEST).isEmpty());
        cast("water", 10);
        bite.set(true);
        remove(-1);
        assertEquals(0L, values.get(BiteAlert.BEST).orElseThrow());
        profile(1);
        assertEquals(250L, values.get(BiteAlert.BEST).orElseThrow());
    }

    @Test
    void missWaitsHalfASecondAndIsCancelledByAnotherBiteOrRemoval() {
        var missed = listen("bite_missed");
        cast("lava", 10);
        bite.set(true);
        bite.set(false);
        now = now.plusMillis(499);
        bobber.set(14L);
        assertTrue(missed.isEmpty());
        bite.set(true);
        now = now.plusMillis(500);
        bobber.set(19L);
        assertTrue(missed.isEmpty());
        bite.set(false);
        now = now.plusMillis(500);
        bobber.set(24L);
        bobber.set(25L);
        assertEquals(List.of(Map.of("liquid", "lava")), missed);
        assertEquals(1L, values.get(BiteAlert.MISSED).orElseThrow());
        bite.set(true);
        bite.set(false);
        remove(400);
        assertTrue(values.get(BiteAlert.REACTION).isEmpty());
        now = now.plusMillis(500);
        cast("lava", 1);
        bite.set(true);
        remove(312);
        assertEquals(1, missed.size());
        assertTrue(FishingTracker.content(values::get).toString().contains("312ms · avg 312ms · 1 missed"));
    }

    @Test
    void markerOnlyHiddenWithReplacementAndReleasedOnDeactivation() {
        var limits = replay.services().renderLimits();
        assertEquals(Limits.NONE, limits.current());
        settings.set(BiteAlert.HIDE_MARKER, true);
        assertEquals(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true), limits.current());
        settings.set(BiteAlert.TITLE, false);
        assertTrue(limits.current().hideBiteMarker());
        settings.set(BiteAlert.SOUND, "none");
        assertEquals(Limits.NONE, limits.current());
        settings.set(BiteAlert.TITLE, true);
        assertTrue(limits.current().hideBiteMarker());
        settings.set(BiteAlert.HIDE_MARKER, false);
        assertEquals(Limits.NONE, limits.current());
        settings.set(BiteAlert.HIDE_MARKER, true);
        replay.kernel().features().shutdown();
        assertEquals(Limits.NONE, limits.current());
    }

    @Test
    void disabledBiteFeatureLeavesTrackerSilent(@TempDir Path folder) {
        ModuleDescriptor module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream().map(f -> f.id().equals(Id.of("fishing.bite"))
                ? new FeatureDescriptor(f.id(), f.scope(), f.rating(), false, f.factory(), f.settings()) : f).toList();
        connect(folder, new ModuleDescriptor(module.id(), module.dependsOn(), features));
        cast("water", 15);
        bite.set(true);
        assertTrue(values.get(FishingTracker.ACTIVE).orElseThrow());
        assertTrue(replay.alerts().isEmpty());
    }

    @Test
    void theTimerCountsDownToTheBite() {
        io.github.maltenn.skyblockultimate.api.value.ValueReader reader = values::get;
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Element.EMPTY, BiteAlert.line(reader));
        cast("water", 41);
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Ui.row("Bobber out", "4.1s"), BiteAlert.line(reader));
        countdown.set(14L);
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Ui.row("Bite in", "1.4s",
                io.github.maltenn.skyblockultimate.api.ui.Tone.INFO), BiteAlert.line(reader));
    }
}
