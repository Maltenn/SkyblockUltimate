package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** An island change is a new connection: every feature starts again with empty fields. */
class WarpTest {
    private static final String ONE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String BOSS = "Revenant Horror IV";
    private static final String SLAIN = "  NICE! SLAYER BOSS SLAIN!";
    private static final String CLAIMED = "  SLAYER QUEST COMPLETE!";

    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        warp("mini1A", "hub");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", ONE);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void quest(String boss, String progress) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                Stream.of("12/14/26 m1A", "Slayer Quest", boss, progress).map(GameText::of).toList()));
    }

    private void tab(String... lines) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.concat(Stream.of("Info"), Stream.of(lines)).map(GameText::of).toList()));
    }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
    }

    private long alerts(String part) {
        return game.alerts().stream().filter(s -> s.contains(part)).count();
    }

    private long lines(String part) {
        return lines.stream().filter(s -> s.contains(part)).count();
    }

    private List<Map<String, Object>> listen(String id) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private Tracker tracker(String id) {
        return game.services().trackers().tracker(Id.of(id));
    }

    private Object value(String id) {
        return values.get(Id.of(id)).orElse(null);
    }

    @Test
    void aQuestAlreadyPastTheLimitGivesNoSpawnWarning() {
        game.kernel().settings().set(SlayerTracker.SPAWN_SOON, true);
        quest(BOSS, "(950/1,000) Combat XP");
        assertEquals(List.of(), game.alerts());
        quest(BOSS, "(960/1,000) Combat XP");
        assertEquals(List.of(), game.alerts());
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "(0/1,000) Combat XP");
        quest(BOSS, "(950/1,000) Combat XP");
        assertEquals(1, lines("Boss in"));
    }

    @Test
    void aWarpDoesNotRepeatTheSpawnWarning() {
        game.kernel().settings().set(SlayerTracker.SPAWN_SOON, true);
        quest(BOSS, "(0/1,000) Combat XP");
        quest(BOSS, "(950/1,000) Combat XP");
        assertEquals(1, lines("Boss in"));
        warp("mini2A", "combat_1");
        quest(BOSS, "(950/1,000) Combat XP");
        quest(BOSS, "(990/1,000) Combat XP");
        assertEquals(1, lines("Boss in"));
    }

    @Test
    void aBossAlreadyUpIsNotAnnounced() {
        var spawned = listen("slayer.boss_spawned");
        quest(BOSS, "Slay the boss!");
        assertEquals(0, alerts("Boss spawned"));
        assertEquals(0, spawned.size());
    }

    @Test
    void theClaimAfterAWarpIsTheSameBoss() {
        var slain = listen("slayer.boss_slain");
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "(0/1,000) Combat XP");
        seconds(60);
        warp("mini2A", "combat_1");
        quest(BOSS, "(500/1,000) Combat XP");
        seconds(60);
        quest(BOSS, "Slay the boss!");
        chat(SLAIN);
        quest(BOSS, "Boss slain!");
        assertEquals(120.0, tracker("slayer").session("seconds"), 5);
        double profit = tracker("slayer").session("profit");
        warp("mini3A", "hub");
        quest(BOSS, "Boss slain!");
        seconds(2);
        chat(CLAIMED);
        assertEquals(1, slain.size());
        assertEquals(1, tracker("slayer").session("kills"));
        assertEquals(1, tracker("slayer").session("bosses_revenant_4"));
        assertEquals(profit, tracker("slayer").session("profit"));
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "(0/1,000) Combat XP");
        chat(SLAIN);
        assertEquals(2, tracker("slayer").session("kills"));
        assertEquals(2, tracker("slayer").session("bosses_revenant_4"));
    }

    @Test
    void theWrongAreaLineComesOncePerIsland() {
        var wrong = listen("slayer.wrong_area");
        for (int i = 0; i < 3; i++) {
            warp("mini" + i + "B", "combat_3");
            quest(BOSS, "(500/1,000) Combat XP");
            warp("mini" + i + "C", "hub");
            quest(BOSS, "(500/1,000) Combat XP");
        }
        assertEquals(1, wrong.size(), wrong.toString());
    }

    @Test
    void unclaimedRewardsAreRemindedOnce() {
        chat("   » Talk to Maddox to claim your Wolf Slayer XP!");
        warp("mini2A", "combat_1");
        warp("mini3A", "hub");
        seconds(10);
        warp("mini2A", "combat_1");
        warp("mini3A", "hub");
        assertEquals(1, lines("Slayer rewards waiting: Wolf"), lines.toString());
    }

    @Test
    void theQuestReminderSurvivesTheWarpToMaddox() {
        var reminders = listen("slayer.no_quest");
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "Slay the boss!");
        chat(SLAIN);
        warp("mini2A", "combat_1");
        seconds(60);
        assertEquals(1, reminders.size());
        warp("mini3A", "hub");
        seconds(60);
        assertEquals(1, reminders.size());
    }

    @Test
    void theLevelWarningComesOnce() {
        game.kernel().settings().set(SlayerLevel.ALERT, true);
        tracker("slayer_level").setLabel("zombie", new SlayerLevelState(6, -1, 400, false, "chat").format());
        warp("mini2A", "combat_1");
        for (int i = 0; i < 3; i++) {
            quest(BOSS, "(500/1,000) Combat XP");
            warp("mini" + i + "B", "combat_1");
        }
        quest(BOSS, "(500/1,000) Combat XP");
        assertEquals(1, lines("to Zombie LVL 7"), lines.toString());
    }

    @Test
    void vanquisherPityKeepsEveryKill() {
        warp("mini2A", "crimson_isle");
        for (int i = 0; i < 7; i++) {
            Deaths.post(game, new MobDied(i, "Bezal", OptionalLong.empty(), List.of(), true));
        }
        assertEquals(7L, value("vanquisher.kills_since"));
        warp("mini3A", "hub");
        warp("mini4A", "crimson_isle");
        assertEquals(7L, value("vanquisher.kills_since"));
    }

    @Test
    void anEggOnArrivalIsNoKill() {
        var killed = listen("area_boss.killed");
        warp("mini2A", "combat_3");
        tab("Egg respawning!");
        assertEquals(0, killed.size());
    }

    /** The profile line comes a second or two after the location, often after the tab list. */
    private void warpWithTab(String mode, String... lines) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini9A", "SKYBLOCK", null, mode, null));
        tab(lines);
        game.ticks(20);
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + ONE);
        game.ticks(20);
    }

    @Test
    void theTabListBeforeTheProfileLineStays() {
        warpWithTab("combat_3", "Protector: 3");
        assertEquals("3", value("area_boss.protector_stage"));
        assertEquals(3L, value("protector.stage"));
        warpWithTab("combat_3", "Dragon: (Wise)");
        assertEquals("Wise", value("dragon.kind"));
        warpWithTab("hub", "Stats:", " Ferocity: 90");
        assertEquals(90.0, value("combat.ferocity"));
        warpWithTab("crimson_isle", "Mage Reputation:");
        chat(RescuePatterns.RECRUITER.examples().getFirst());
        assertEquals("mage", values.get(Rescue.FACTION).orElseThrow());
    }

    @Test
    void theBroodmotherArrivalLineComesOnce() {
        game.kernel().settings().set(Broodmother.ARRIVAL, true);
        warpWithTab("combat_1", "Broodmother: Soon");
        assertEquals(1, alerts("chat [SBU] Broodmother"), game.alerts().toString());
        assertEquals("soon", value("area_boss.broodmother_stage"));
    }

    private void hit(int id, String splash) {
        game.accept(new Facts.Entities("Me", 0, 64, 0,
                List.of(new SeenEntity(id, SeenEntity.NAME_TAG, splash, 2, 65, 0, 0.5, 2))));
    }

    @Test
    void sessionCountersSurviveAWarpOnly() {
        chat("CAUGHT! You cocooned a Crypt Ghoul!");
        hit(1, "1,200");
        assertEquals(1200L, value("combat.damage_session"));
        warp("mini2A", "combat_1");
        assertEquals(1L, value("cocoon.session"));
        assertEquals(1200L, value("combat.damage_session"));
        assertEquals(1200L, value("combat.damage_biggest"));
        hit(2, "300");
        assertEquals(1500L, value("combat.damage_session"));

        game.kernel().settings().set(Setting.toggle("combat.cocoon.enabled", true), false);
        game.kernel().features().refresh();
        game.kernel().settings().set(Setting.toggle("combat.cocoon.enabled", true), true);
        game.kernel().features().refresh();
        assertEquals(0L, value("cocoon.session"));

        chat("CAUGHT! You cocooned a Crypt Ghoul!");
        game.warp("mini3A", "combat_1", "Banana", ONE.replace('6', '7'));
        assertEquals(0L, value("cocoon.session"));
        assertNull(value("combat.damage_session"));
    }

    @Test
    void anotherProfileGetsItsOwnReminders() {
        var wrong = listen("slayer.wrong_area");
        warp("mini2A", "combat_3");
        quest(BOSS, "(500/1,000) Combat XP");
        game.warp("mini2A", "combat_3", "Banana", ONE.replace('6', '7'));
        quest(BOSS, "(500/1,000) Combat XP");
        assertEquals(2, wrong.size());
    }

    @Test
    void aLongBreakStartsTheSlayerClockAgain() {
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "(0/1,000) Combat XP");
        game.accept(new Facts.Connection(false));
        now = now.plusSeconds(3600);
        warp("mini2A", "combat_1");
        quest(BOSS, "(500/1,000) Combat XP");
        seconds(60);
        chat(SLAIN);
        assertEquals(60.0, tracker("slayer").session("seconds"), 5);
    }

    @Test
    void aLateSidebarAfterTheKillIsNoSecondBoss() {
        var spawned = listen("slayer.boss_spawned");
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "(0/1,000) Combat XP");
        quest(BOSS, "Slay the boss!");
        chat(SLAIN);
        // The purse line changes first, the boss line a moment later.
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                Stream.of("12/14/26 m1A", "Purse: 1,200", "Slayer Quest", BOSS, "Slay the boss!")
                        .map(GameText::of).toList()));
        quest(BOSS, "Boss slain!");
        assertEquals(1, spawned.size());
        assertEquals(1, alerts("Boss spawned"));
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "(0/1,000) Combat XP");
        quest(BOSS, "Slay the boss!");
        assertEquals(2, spawned.size());
    }

    @Test
    void theQuestReminderComesWhileTheBossWaitsToBeClaimed() {
        var reminders = listen("slayer.no_quest");
        chat("  SLAYER QUEST STARTED!");
        quest(BOSS, "Slay the boss!");
        chat(SLAIN);
        quest(BOSS, "Boss slain!");
        seconds(10);
        assertEquals(1, reminders.size());
        assertEquals(10L, value("slayer.no_quest_seconds"));
        chat(CLAIMED);
        seconds(10);
        assertEquals(1, reminders.size());
        assertEquals(20L, value("slayer.no_quest_seconds"));
    }

    @Test
    void aSlainBossHasNoWrongArea() {
        var wrong = listen("slayer.wrong_area");
        var enderman = "Voidgloom Seraph III";
        warp("mini2A", "combat_3");
        chat("  SLAYER QUEST STARTED!");
        quest(enderman, "(0/1,000) Combat XP");
        quest(enderman, "Slay the boss!");
        chat(SLAIN);
        quest(enderman, "Boss slain!");
        warp("mini3A", "hub");
        quest(enderman, "Boss slain!");
        assertNull(value("slayer.wrong_state"));
        assertEquals(0, wrong.size());
        chat("  SLAYER QUEST STARTED!");
        quest(enderman, "(0/1,000) Combat XP");
        assertEquals("wrong_area", value("slayer.wrong_state"));
        assertEquals(1, wrong.size());
    }
}
