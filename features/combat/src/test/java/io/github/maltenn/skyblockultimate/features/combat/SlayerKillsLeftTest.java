package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerKillsLeftTest {
    private static final String BOSS = "Revenant Horror IV";
    private static final String KEY = "Revenant Horror|Crypt Ghoul";
    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness harness;
    private List<String> lines;
    private Values values;
    private Tracker history;
    private int id;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(harness);
        values = harness.kernel().services().get(Values.class);
        history = harness.kernel().services().get(Trackers.class).tracker(Id.of("slayer_mobs"));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private void bar(String boss, String line) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("Slayer Quest"), GameText.of(boss), GameText.of(line))));
    }

    private void xp(int amount) {
        bar(BOSS, amount + "/2000 Combat XP");
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void death(String name, boolean own) {
        Deaths.post(harness, new MobDied(++id, name, OptionalLong.empty(), List.of(), own));
    }

    private void kill(int amount) {
        death("Crypt Ghoul", true);
        xp(amount);
    }

    private void hidden() {
        assertTrue(values.get(SlayerTracker.KILL_TARGET).isEmpty());
        assertTrue(values.get(SlayerTracker.KILL_TARGET_LEFT).isEmpty());
        assertTrue(values.get(SlayerTracker.KILL_TARGET_XP).isEmpty());
        assertTrue(values.get(SlayerTracker.KILLS_LEFT_BY_MOB).isEmpty());
    }

    @Test
    void bothOrdersFeedTargetPaceAndSortedList() {
        xp(0);
        death("Crypt Ghoul", true);
        now = now.plusMillis(1500);
        xp(100);
        assertEquals(19L, values.get(SlayerTracker.KILL_TARGET_LEFT).orElseThrow());
        now = now.plusMillis(500);
        xp(300);
        now = now.plusSeconds(1);
        death("Revenant", false);
        assertEquals("Revenant", values.get(SlayerTracker.KILL_TARGET).orElseThrow());
        assertEquals(200.0, values.get(SlayerTracker.XP_PER_KILL).orElseThrow());
        assertEquals(9L, values.get(SlayerTracker.KILLS_LEFT).orElseThrow());
        assertEquals(14L, values.get(SlayerTracker.SPAWN_ETA_SECONDS).orElseThrow());
        assertEquals("Revenant 9 · Crypt Ghoul 17", values.get(SlayerTracker.KILLS_LEFT_BY_MOB).orElseThrow());
        harness.kernel().services().get(Settings.class).set(SlayerTracker.KILLS_BY_MOB, false);
        hidden();
        assertEquals(150.0, values.get(SlayerTracker.XP_PER_KILL).orElseThrow());
        assertEquals(12L, values.get(SlayerTracker.KILLS_LEFT).orElseThrow());
        kill(500);
        assertEquals("100.0;1", history.label(KEY).orElseThrow());
    }

    @Test
    void expiredOrAmbiguousDeathsLeaveOnlyGenericMean() {
        xp(0);
        xp(100);
        now = now.plusMillis(1501);
        death("Crypt Ghoul", true);
        death("Revenant", true);
        xp(300);
        death("Crypt Ghoul", true);
        death("Atoned Champion", false);
        xp(400);
        death("Crypt Ghoul", false);
        death("Crypt Ghoul", false);
        xp(500);
        death("Crypt Ghoul", true);
        now = now.plusMillis(1501);
        xp(600);
        hidden();
        assertTrue(history.label(KEY).isEmpty());
        assertEquals(120.0, values.get(SlayerTracker.XP_PER_KILL).orElseThrow());
    }

    @Test
    void sameMobBurstSplitsGainAndPrefersOwnDeaths() {
        xp(0);
        death("Revenant", false);
        death("Crypt Ghoul", true);
        kill(200);
        assertEquals(100.0, values.get(SlayerTracker.KILL_TARGET_XP).orElseThrow());
        assertEquals(18L, values.get(SlayerTracker.KILLS_LEFT).orElseThrow());
    }

    private MobDied bow(String name) {
        var death = new MobDied(++id, name, OptionalLong.empty(), List.of(), false);
        Deaths.post(harness, death);
        return death;
    }

    @Test
    void bowKillsTeachOnceTheirXpShows() {
        xp(0);
        var first = bow("Crypt Ghoul");
        var second = bow("Crypt Ghoul");
        bow("Revenant");
        xp(200);
        assertTrue(history.label(KEY).isEmpty());
        now = now.plusMillis(300);
        Deaths.creditLate(harness, first);
        Deaths.creditLate(harness, second);
        assertTrue(history.label(KEY).isEmpty());
        now = now.plusMillis(1000);
        harness.ticks(20);
        assertEquals("100.0;1", history.label(KEY).orElseThrow());
        assertEquals("Crypt Ghoul", values.get(SlayerTracker.KILL_TARGET).orElseThrow());
        assertEquals(18L, values.get(SlayerTracker.KILLS_LEFT).orElseThrow());
        assertTrue(history.label("Revenant Horror|Revenant").isEmpty());
        // The proof can also come before the sidebar moves.
        var third = bow("Crypt Ghoul");
        bow("Revenant");
        Deaths.creditLate(harness, third);
        xp(300);
        assertEquals("100.0;2", history.label(KEY).orElseThrow());
    }

    @Test
    void lateProofAfterANewQuestTeachesNothing() {
        xp(0);
        var kill = bow("Crypt Ghoul");
        bow("Revenant");
        xp(100);
        chat("SLAYER QUEST STARTED!");
        xp(0);
        Deaths.creditLate(harness, kill);
        now = now.plusSeconds(1);
        harness.ticks(20);
        assertTrue(history.label(KEY).isEmpty());
    }

    @Test
    void killsAndResetsNeverTrain() {
        bar("Riftstalker Bloodfiend IV", "0/40 Kills");
        death("Thrall", true);
        bar("Riftstalker Bloodfiend IV", "2/40 Kills");
        assertTrue(history.label("Riftstalker Bloodfiend|Thrall").isEmpty());
        assertEquals(38L, values.get(SlayerTracker.KILLS_LEFT).orElseThrow());
        xp(500);
        kill(0);
        xp(100);
        hidden();
        assertTrue(history.label(KEY).isEmpty());
    }

    @Test
    void movingAverageSurvivesProfileAndTierSwitchWithQuestCap() {
        String profile = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(profile);
        history.setLabel(KEY, "NaN;3");
        xp(0);
        kill(100);
        kill(300);
        assertEquals("130.0;2", history.label(KEY).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        hidden();
        assertTrue(history.label(KEY).isEmpty());
        chat(profile);
        bar("Revenant Horror I", "0/100 Combat XP");
        death("Crypt Ghoul", true);
        assertEquals(130.0, values.get(SlayerTracker.KILL_TARGET_XP).orElseThrow());
        assertEquals(2L, values.get(SlayerTracker.KILL_TARGET_LEFT).orElseThrow());
        assertEquals(2L, values.get(SlayerTracker.KILLS_LEFT).orElseThrow());
    }

    @Test
    void largeShiftNotifiesOncePerQuest() {
        List<Map<String, Object>> changes = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.mob_xp_changed"), changes::add);
        xp(0);
        kill(100);
        kill(200);
        kill(300);
        kill(500);
        kill(800);
        assertEquals(List.of(Map.of("boss", BOSS, "mob", "Crypt Ghoul", "old", 100.0, "new", 200.0)), changes);
        chat("SLAYER QUEST STARTED!");
        xp(0);
        kill(10);
        assertEquals(2, changes.size());
    }

    @Test
    void boundariesClearAllMobValues() {
        for (String line : List.of("SLAYER QUEST STARTED!", "SLAYER QUEST FAILED!", "NICE! SLAYER BOSS SLAIN!")) {
            xp(0);
            kill(100);
            assertTrue(values.get(SlayerTracker.KILL_TARGET).isPresent());
            chat(line);
            hidden();
        }
        xp(0);
        kill(100);
        bar(BOSS, "Slay the boss!");
        hidden();
    }

    @Test
    void ignoresPlayerNamesAndMixedBossGroups() {
        xp(0);
        death(" ", true);
        death("Player_123", true);
        death("[VIP] Player", true);
        xp(100);
        now = now.plusSeconds(2);
        death("Crypt Ghoul", true);
        Deaths.post(harness, new MobDied(++id, "Revenant Horror", OptionalLong.empty(),
                List.of("☠ Revenant Horror"), false));
        xp(200);
        death("Atoned Champion", true);
        death("Crypt Ghoul", false);
        xp(300);
        hidden();
        death("Atoned Champion", true);
        xp(500);
        assertEquals("Atoned Champion", values.get(SlayerTracker.KILL_TARGET).orElseThrow());
    }

    /** Live bosses have no skull, only the owner line: their death is no kill to farm. */
    @Test
    void theBossYouKilledIsNoTarget() {
        xp(0);
        Deaths.post(harness, new MobDied(++id, "Conjoined Brood", OptionalLong.empty(),
                List.of("[Lv396] \uE074 Conjoined Brood 0/20M❤", "Player1's SLAYER BOSS"), true));
        xp(200);
        hidden();
    }

    /** Turning the built-in line off is what a player with an own rule for it does. */
    @Test
    void spawnSoonStillFiresForOwnRulesWithTheLineOff() {
        List<Map<String, Object>> warnings = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.spawn_soon"), warnings::add);
        harness.kernel().settings().set(SlayerTracker.SPAWN_SOON, false);
        xp(0);
        kill(400);
        chat("SLAYER QUEST STARTED!");
        bar("Revenant Horror III", "300/1000 Combat XP");
        bar("Revenant Horror III", "301/1000 Combat XP");
        assertEquals(1, warnings.size());
        assertEquals(List.of(), lines);
    }

    @Test
    void rememberedTargetFeedsSpawnWarningAndExpiresWithoutQuestKill() {
        harness.kernel().settings().set(SlayerTracker.SPAWN_SOON, true);
        List<Map<String, Object>> warnings = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.spawn_soon"), warnings::add);
        xp(0);
        kill(400);
        chat("SLAYER QUEST STARTED!");
        bar("Revenant Horror III", "300/1000 Combat XP");
        assertEquals(2L, warnings.getFirst().get("kills_left"));
        assertEquals("Boss in ~2 kills", lines.getFirst());
        now = now.plusSeconds(301);
        bar("Revenant Horror III", "301/1000 Combat XP");
        hidden();
    }

    @Test
    void evictsLeastRecentlySampledMob() {
        xp(0);
        for (int i = 1; i <= 24; i++) {
            death("Mob " + i, true);
            xp(i);
        }
        death("Mob 1", true);
        xp(25);
        kill(26);
        assertTrue(history.label("Revenant Horror|Mob 1").isPresent());
        assertTrue(history.label("Revenant Horror|Mob 2").isEmpty());
    }
}
