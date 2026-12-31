package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.RngMeter;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The slayer tracker through the real wiring: sidebar quest lines, chat, alerts, triggers and values. */
class CombatTest {
    @TempDir
    Path folder;

    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness harness;
    private List<String> lines;
    private Values values;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now, modules.toArray(ModuleDescriptor[]::new));
        lines = Lines.of(harness);
        harness.kernel().settings().set(BossHighlight.BOX, true);
        harness.prices().name("SCYTHE_BLADE", "Scythe Blade").lowestBin("SCYTHE_BLADE", 18_200_000)
                .name("FOUL_FLESH", "Foul Flesh").bazaar("FOUL_FLESH", 30_000, 25_000);
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static Facts.Scoreboard sidebar(String... quest) {
        List<GameText> lines = Stream.concat(Stream.of("12/14/26 m1A", " Late Winter 14th", "Purse: 1,000"),
                Stream.of(quest)).map(GameText::of).toList();
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines);
    }

    private static Facts.Chat chat(String text) {
        return new Facts.Chat(GameText.of(text), false);
    }

    /** Marc, 2026-12-30: hitboxes of slayer mobs only for who asks for them. */
    @Test
    void slayerMobsStartWithoutBoxes() {
        for (var box : List.of(BossHighlight.BOX, SlayerMinibosses.BOX, BlazeDaggers.BOX, Bloodfiend.OUTLINE, Tarantula.OUTLINE)) {
            assertFalse(box.defaultValue(), box.id().toString());
        }
    }

    @Test
    void meterLearnsPositiveGainsAndRoundsUpOnlyTheLastBoss() {
        RngMeter meter = RngMeter.EMPTY.select("Blade", "", 0, 1_001);
        assertEquals(-1, meter.bossesLeft());
        meter = meter.afterBoss(100, true).afterBoss(300, true).afterBoss(300, true);
        assertEquals(4, meter.bossesLeft(), "as the last boss gave, not the average");
        assertEquals("~5 bosses · ~1h 15m", SlayerRng.estimate(5, 4));
        assertEquals("~1 boss", SlayerRng.estimate(1, 0));
        assertEquals(0, meter.afterBoss(1_100, true).bossesLeft());
        assertEquals(100, meter.afterBoss(1_100, true).percent());
        assertEquals(6, meter.afterBoss(0, true).bossesLeft());
    }

    private void meterMenu(String title, String... progress) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:stone", null, 1, GameText.of("Other"),
                        List.of(GameText.of("Slayer XP: 1/2"))),
                new SlotItem(11, "minecraft:stone", "SCYTHE_BLADE", 1, GameText.of("Scythe Blade"),
                        Stream.concat(Stream.of(progress), Stream.of("SELECTED")).map(GameText::of).toList()))));
        harness.accept(new Facts.MenuClosed(1));
    }

    @Test
    void rngReadsSelectedDropAndWarnsOncePerCrossingEvenAfterSidebarClears() {
        List<Map<String, Object>> near = new ArrayList<>();
        List<Map<String, Object>> full = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.rng.near"), near::add);
        harness.services().triggers().listen(Id.of("slayer.rng.full"), full::add);
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        meterMenu("Catacombs RNG Meter", "Slayer XP: 9,000/10,000");
        meterMenu("Revenant Horror RNG Meter", "Slayer XP: 100/0");
        assertEquals(Optional.empty(), values.get(SlayerRng.PERCENT));
        meterMenu("Revenant Horror RNG Meter", "Slayer XP: 8,500/10,000");
        assertEquals(Optional.of("Scythe Blade 18.2M"), values.get(SlayerRng.DROP));
        assertEquals(Optional.of(85.0), values.get(SlayerRng.PERCENT));
        harness.accept(sidebar());
        harness.accept(chat("Player: RNG Meter - 9,500 Stored XP"));
        harness.accept(chat("   RNG Meter - 9,000 Stored XP"));
        harness.accept(chat("   RNG Meter - 9,000 Stored XP"));
        assertEquals(Optional.of(2L), values.get(Id.of("slayer.rng.bosses_left")));
        assertEquals(1, near.size());
        harness.accept(chat("   RNG Meter - 10,000 Stored XP"));
        harness.accept(chat("   RNG Meter - 10,000 Stored XP"));
        assertEquals(1, full.size());
        assertEquals(List.of("Scythe Blade meter at 90%", "Scythe Blade meter full!"), lines);
        assertEquals(List.of("sound BELL"), harness.alerts());
        assertEquals(Optional.of(0L), values.get(SlayerRng.LEFT));
        now = now.plusSeconds(16);
        harness.accept(chat("   RNG Meter - 0 Stored XP"));
        assertEquals(Optional.of(100.0), values.get(SlayerRng.PERCENT));
    }

    @Test
    void rngReadsTheSelectedDropsTwoLineMeter() {
        // Live (recording 2026-12-17) only the drops that are not selected say "Slayer XP: a/b".
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        meterMenu("Revenant Horror RNG Meter", "Progress: 10%", "                    2,500,000/25M", "");
        assertEquals(Optional.of(10.0), values.get(SlayerRng.PERCENT));
        assertEquals(Optional.of("Scythe Blade 18.2M"), values.get(SlayerRng.DROP));
    }

    @Test
    void lateProfileIdKeepsTheMenuAndRestoredXpIsNotASingleKill() {
        String profile = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        meterMenu("Zombie RNG Meter", "Slayer XP: 0/10,000");
        harness.accept(chat(profile));
        harness.accept(chat("   RNG Meter - 500 Stored XP"));
        assertEquals(Optional.of(19L), values.get(SlayerRng.LEFT));
        harness.ticks(201);
        start();
        harness.accept(chat(profile));
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        harness.accept(chat("   RNG Meter - 5,000 Stored XP"));
        assertEquals(Optional.of(10L), values.get(SlayerRng.LEFT));
    }

    /** Forty Tier III bosses (100 XP each), then the first Tier IV boss (500 XP). */
    @Test
    void theMeterFollowsAChangeOfTier() {
        harness.accept(sidebar("Slayer Quest", "Revenant Horror III"));
        meterMenu("Zombie RNG Meter", "Slayer XP: 0/50,000");
        for (int boss = 1; boss <= 40; boss++) {
            harness.accept(chat(String.format(java.util.Locale.ROOT, "   RNG Meter - %,d Stored XP", 100 * boss)));
        }
        assertEquals(Optional.of(460L), values.get(SlayerRng.LEFT));
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        harness.accept(chat("   RNG Meter - 4,500 Stored XP"));
        assertEquals(Optional.of(91L), values.get(SlayerRng.LEFT));
    }

    @Test
    void rngRestoresTheProfileAndBossWithoutReopeningTheMenu() {
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        harness.accept(chat(first));
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        meterMenu("Zombie RNG Meter", "Slayer XP: 8,500/10,000");
        harness.accept(chat("   RNG Meter - 9,000 Stored XP"));
        harness.accept(sidebar("Slayer Quest", "Sven Packmaster IV"));
        assertEquals(Optional.empty(), values.get(SlayerRng.PERCENT));
        harness.accept(chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17"));
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        assertEquals(Optional.empty(), values.get(SlayerRng.PERCENT));
        harness.accept(chat(first));
        harness.accept(sidebar("Slayer Quest", "Revenant Horror V"));
        assertEquals(Optional.of(90.0), values.get(SlayerRng.PERCENT));
        assertEquals(Optional.of(2L), values.get(SlayerRng.LEFT));
        assertEquals(Optional.of("Scythe Blade 18.2M"), values.get(SlayerRng.DROP));
        assertEquals(1, lines.size());
    }

    /** The scoreboard has the quest and the boss its name tag: the card waits until something is near. */
    @Test
    void theSlayerCardIsQuietUntilItMatters() {
        var quest = io.github.maltenn.skyblockultimate.api.hud.HudWidget.builder("combat.slayer").name("Slayer")
                .content(SlayerTracker::content).preview(SlayerTracker.BOSS, "Revenant Horror IV")
                .preview(SlayerTracker.SESSION, 3L).preview(SlayerProfit.PROFIT_SESSION, 50_000L)
                .preview(SlayerTracker.KILLS_LEFT, 40L);
        assertEquals(Element.EMPTY, SlayerTracker.content(quest.build().previewReader()));
        quest.preview(SlayerTracker.KILLS_LEFT, 5L);
        assertEquals(Element.EMPTY, SlayerTracker.content(quest.build().previewReader()), "kills left only on request");
        String near = SlayerTracker.content(quest.build().previewReader(), true, 2, 1).toString();
        assertTrue(near.contains("Boss in") && !near.contains("Bosses killed"), near);
        quest.preview(SlayerTracker.KILLS_LEFT, 0L).preview(BossHighlight.HEALTH, 2_000_000L).preview(BossHighlight.TIMER, "02:41");
        assertEquals(Element.EMPTY, SlayerTracker.content(quest.build().previewReader()));
        String late = SlayerTracker.content(quest.preview(BossHighlight.TIMER, "00:29").build().previewReader()).toString();
        assertTrue(late.contains("Time left") && !late.contains("Boss health"), late);
        quest.preview(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED, true);
        String all = SlayerTracker.content(quest.build().previewReader()).toString();
        for (String part : List.of("Boss health", "Bosses killed", "Session profit")) assertTrue(all.contains(part), part);
    }

    @Test
    void slayerLeavesTheSidebarSlotFreeForIslandCards() {
        assertEquals(Element.EMPTY, SlayerTracker.content(values));
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED).set(true);
        for (String island : List.of("hub", "garden", "dungeon")) {
            harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
            harness.accept(sidebar("Slayer Quest", " Revenant Horror IV", " (1,234/2,400) Combat XP"));
            assertEquals(Optional.of("Revenant Horror IV"), values.get(SlayerTracker.BOSS));
            assertEquals(island.equals("hub"), SlayerTracker.content(values) instanceof Element.Box, island);
        }
    }

    @Test
    void readsTheQuestFromTheSidebar() {
        harness.accept(sidebar("Slayer Quest", " Revenant Horror IV", " (1,234/2,400) Combat XP"));
        assertEquals(Optional.of("Revenant Horror IV"), values.get(SlayerTracker.BOSS));
        assertEquals(Optional.of("1,234/2,400 Combat XP"), values.get(SlayerTracker.PROGRESS));
        harness.accept(sidebar());
        assertEquals(Optional.empty(), values.get(SlayerTracker.BOSS));
    }

    @Test
    void warningSurvivesFlickerAndRearmsOnQuestBoundaries() {
        harness.kernel().settings().set(SlayerTracker.SPAWN_SOON, true);
        List<Map<String, Object>> warnings = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.spawn_soon"), warnings::add);
        progress("84/100 Combat XP");
        progress("85/100 Combat XP");
        progress("90/100 Combat XP");
        harness.accept(sidebar());
        assertSpawnValuesHidden();
        progress("90/100 Combat XP");
        progress("95/100 Combat XP");
        assertEquals(1, warnings.size());
        assertEquals(List.of("Boss in ~15 kills"), lines);
        progress("86/100 Combat XP");
        assertEquals(2, warnings.size());
        for (String message : List.of("SLAYER QUEST STARTED!", "SLAYER QUEST FAILED!", "NICE! SLAYER BOSS SLAIN!")) {
            int before = warnings.size();
            harness.accept(chat(message));
            assertSpawnValuesHidden();
            progress((87 + before) + "/100 Combat XP");
            assertEquals(before + 1, warnings.size(), message);
        }
        harness.accept(sidebar("Slayer Quest", "Revenant Horror V", "95/100 Combat XP"));
        assertEquals(6, warnings.size());
        assertEquals(Optional.empty(), values.get(SlayerTracker.XP_PER_KILL));
        harness.accept(sidebar("Slayer Quest", "Sven Packmaster V", "95/100 Combat XP"));
        assertEquals(7, warnings.size());
    }

    private void progress(String line) {
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV", line));
    }

    private void assertSpawnValuesHidden() {
        for (String key : List.of("xp_current", "xp_needed", "xp_left", "spawn_percent", "xp_per_kill",
                "kills_left", "spawn_eta_seconds")) {
            assertEquals(Optional.empty(), values.get(Id.of("slayer." + key)), key);
        }
    }

    @Test
    void jumpingToBossOnlyFiresSpawnAlert() {
        progress("(1,200/2,400) Combat XP");
        assertEquals(Optional.of(1200L), values.get(SlayerTracker.XP_CURRENT));
        progress("Slay the boss!");
        assertSpawnValuesHidden();
        assertEquals(List.of("card Boss spawned: Revenant Horror IV", "sound WARNING"), harness.alerts());
    }

    @Test
    void parsesCompactProgressAndRiftKillsWithoutLearningRiftStepSizes() {
        progress("(4.2k/4.8k) Combat XP");
        assertEquals(Optional.of("4.2k/4.8k Combat XP"), values.get(SlayerTracker.PROGRESS));
        assertEquals(Optional.of(4200L), values.get(SlayerTracker.XP_CURRENT));
        assertEquals(Optional.of(4800L), values.get(SlayerTracker.XP_NEEDED));
        assertEquals(Optional.of(600L), values.get(SlayerTracker.XP_LEFT));
        assertEquals(Optional.of(87.5), values.get(SlayerTracker.SPAWN_PERCENT));
        progress("0.001234M/1M Combat XP");
        assertEquals(Optional.of(1234L), values.get(SlayerTracker.XP_CURRENT));
        assertEquals(Optional.of(1000000L), values.get(SlayerTracker.XP_NEEDED));
        progress("1/0 Combat XP");
        assertSpawnValuesHidden();
        harness.accept(sidebar("Slayer Quest", "Riftstalker Bloodfiend IV", "(30/40) Kills"));
        harness.accept(sidebar("Slayer Quest", "Riftstalker Bloodfiend IV", "38/40 Kills"));
        assertEquals(Optional.of(2L), values.get(SlayerTracker.KILLS_LEFT));
        assertEquals(Optional.of(1.0), values.get(SlayerTracker.XP_PER_KILL));
        assertEquals(Optional.of(95.0), values.get(SlayerTracker.SPAWN_PERCENT));
    }

    @Test
    void learnsPositiveStepsAcrossQuestsAndRoundsKillsUp() {
        harness.kernel().settings().set(SlayerTracker.SPAWN_SOON, true);
        progress("0/100 Combat XP");
        progress("20/100 Combat XP");
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV", "20/100 Combat XP", "Extra"));
        progress("50/100 Combat XP");
        assertEquals(Optional.of(25.0), values.get(SlayerTracker.XP_PER_KILL));
        assertEquals(List.of("Boss in ~2 kills"), lines);
        harness.accept(chat("SLAYER QUEST STARTED!"));
        progress("49/100 Combat XP");
        assertEquals(Optional.of(3L), values.get(SlayerTracker.KILLS_LEFT));
        assertEquals(Optional.empty(), values.get(SlayerTracker.SPAWN_ETA_SECONDS));
        assertEquals(1, lines.size());
        harness.accept(chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"));
        assertEquals(Optional.of(25.0), values.get(SlayerTracker.XP_PER_KILL));
        harness.accept(chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17"));
        progress("50/100 Combat XP");
        assertEquals(Optional.empty(), values.get(SlayerTracker.XP_PER_KILL));
    }

    @Test
    void etaThresholdUsesRecentPaceAndExpiresWhileIdle() {
        harness.kernel().settings().set(SlayerTracker.SPAWN_SOON, true);
        harness.kernel().services().get(Settings.class).set(SlayerTracker.SPAWN_SOON_KILLS, 0L);
        List<Map<String, Object>> warnings = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.spawn_soon"), warnings::add);
        progress("0/100 Combat XP");
        now = now.plusSeconds(60);
        progress("40/100 Combat XP");
        now = now.plusSeconds(61);
        progress("50/100 Combat XP");
        assertEquals(Optional.of(300L), values.get(SlayerTracker.SPAWN_ETA_SECONDS));
        assertEquals(0, warnings.size());
        harness.accept(chat("SLAYER QUEST STARTED!"));
        progress("10/100 Combat XP");
        now = now.plusSeconds(8);
        harness.services().alerts().line("Other news", 3);
        lines.clear();
        progress("55/100 Combat XP");
        assertEquals("Boss in ~8s", values.get(io.github.maltenn.skyblockultimate.api.value.ValueKey.of(
                "sbu.alert.line", String.class)).orElseThrow(), "eight seconds do not wait for other news");
        assertEquals(Optional.of(8L), values.get(SlayerTracker.SPAWN_ETA_SECONDS));
        assertEquals(List.of(Map.of("boss", "Revenant Horror IV", "percent", 55.0, "xp_left", 45L,
                "kills_left", 2L, "eta_seconds", 8L)), warnings);
        assertEquals(List.of("Boss in ~8s"), lines);
        now = now.plusSeconds(61);
        harness.ticks(21);
        assertEquals(Optional.empty(), values.get(SlayerTracker.SPAWN_ETA_SECONDS));
    }

    @Test
    void zeroDisablesKillsAndSecondsAndToggleMutesPercent() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(SlayerTracker.SPAWN_SOON_KILLS, 0L);
        settings.set(SlayerTracker.SPAWN_SOON_SECONDS, 0L);
        settings.set(SlayerTracker.SPAWN_SOON_PERCENT, 95L);
        progress("0/100 Combat XP");
        now = now.plusSeconds(8);
        progress("50/100 Combat XP");
        assertEquals(Optional.of(1L), values.get(SlayerTracker.KILLS_LEFT));
        assertEquals(Optional.of(8L), values.get(SlayerTracker.SPAWN_ETA_SECONDS));
        progress("90/100 Combat XP");
        assertEquals(List.of(), harness.alerts());
        settings.set(SlayerTracker.SPAWN_SOON, false);
        progress("96/100 Combat XP");
        assertEquals(List.of(), harness.alerts());
    }

    @Test
    void alertsOnceWhenTheBossSpawnsAndCountsKills() {
        List<Map<String, Object>> slain = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.boss_slain"), slain::add);
        harness.accept(chat("  SLAYER QUEST STARTED!"));
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph III", "(2,000/2,000) Combat XP"));
        now = now.plusSeconds(100);
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph III", "Slay the boss!"));
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph III", "Slay the boss!", "Purse: 1,001"));
        assertEquals(List.of("card Boss spawned: Voidgloom Seraph III", "sound WARNING"), harness.alerts());
        now = now.plusSeconds(20);
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        assertEquals(1, slain.size());
        assertEquals("Voidgloom Seraph III", slain.get(0).get("boss"));
        assertEquals(120L, slain.get(0).get("seconds"));
        assertEquals(Optional.of(1L), values.get(SlayerTracker.SESSION));
        assertEquals(Optional.of(120L), values.get(SlayerTracker.AVERAGE));
    }

    @Test
    void liveQuestCompleteCountsTheKillOnce() {
        // 2026-12-17 recording: an instant claim shows only "QUEST COMPLETE", then the next quest.
        harness.accept(chat("  SLAYER QUEST STARTED!"));
        now = now.plusSeconds(60);
        harness.accept(chat("  SLAYER QUEST COMPLETE!"));
        harness.accept(chat("  SLAYER QUEST STARTED!"));
        assertEquals(Optional.of(1L), values.get(SlayerTracker.SESSION));
        assertEquals(Optional.of(60L), values.get(SlayerTracker.AVERAGE));
        // Killed, then claimed at Maddox later: one boss.
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        harness.accept(chat("  SLAYER QUEST COMPLETE!"));
        assertEquals(Optional.of(2L), values.get(SlayerTracker.SESSION));
    }

    @Test
    void spawnAlertCanBeSwitchedOff() {
        harness.kernel().services().get(Settings.class).set(SlayerTracker.SPAWN_ALERT, false);
        harness.accept(sidebar("Slayer Quest", "Tarantula Broodfather II", "Slay the boss!"));
        assertEquals(List.of(), harness.alerts());
    }

    @Test
    void aFailedQuestDoesNotCountTime() {
        harness.accept(chat("  SLAYER QUEST STARTED!"));
        now = now.plusSeconds(300);
        harness.accept(chat("  SLAYER QUEST FAILED!"));
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        assertEquals(Optional.of(1L), values.get(SlayerTracker.SESSION));
        assertEquals(Optional.empty(), values.get(SlayerTracker.AVERAGE));
    }

    private static Facts.SeenEntity tag(int id, String name, double y) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.NAME_TAG, name, 10, y, 10, 0.5, 1.975);
    }

    private Facts.Entities bossNear(String owner, String health) {
        return new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(20, Facts.SeenEntity.MOB, null, 10, 64, 10, 0.6, 2.9),
                tag(21, "☠ Voidgloom Seraph " + health + "❤", 67.4),
                tag(22, "02:41", 67.1),
                tag(23, "Spawned by: " + owner, 66.8)));
    }

    @Test
    void highlightsYourOwnBossAndPublishesItsHealth() {
        assertEquals(true, harness.session().mobs().wanted(), "the boss highlight needs mobs");
        harness.accept(bossNear("Someone", "15M"));
        assertEquals(List.of(), harness.services().worldShapes().shapes(), "not someone else's boss");
        harness.accept(bossNear("Me", "2.4M"));
        assertEquals(Optional.of(2_400_000L), values.get(BossHighlight.HEALTH));
        assertEquals(Optional.of("02:41"), values.get(BossHighlight.TIMER));
        List<Shape> shapes = harness.services().worldShapes().shapes();
        assertEquals(1, shapes.size());
        Shape.Outline box = (Shape.Outline) shapes.get(0);
        assertFalse(box.throughWalls(), "never through walls");
        assertEquals(0xFFFF5555, box.argb());
        SafeMarks.check(harness, 0xFF5555, Tone.DANGER);
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(Optional.empty(), values.get(BossHighlight.HEALTH));
        assertEquals(List.of(), harness.services().worldShapes().shapes());
    }

    /** The Tier V Wolf boss: SkyHanni MobFilter.kt and WolfSlayerFeatures.kt. */
    @Test
    void packmasterSoulKeepsItsTimerBehindTheStacks() {
        for (String line : List.of("Vulnerable (2s) 1 03:18", "Vulnerable (5s) Protected (80%) 03:18", "03:18")) {
            harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                    new Facts.SeenEntity(20, Facts.SeenEntity.MOB, null, 10, 64, 10, 0.6, 0.85),
                    tag(21, "[Lv487]  \uE083 Packmaster Soul 28.4M/40M❤", 65.6), tag(22, line, 65.3),
                    tag(23, "Me's SLAYER BOSS", 65.0))));
            assertEquals(Optional.of(28_400_000L), values.get(BossHighlight.HEALTH), line);
            assertEquals(Optional.of("03:18"), values.get(BossHighlight.TIMER), line);
        }
    }

    @Test
    void highlightsNamedMobsOnlyWhenAsked() {
        Settings settings = harness.kernel().services().get(Settings.class);
        harness.kernel().services().get(Settings.class).set(BossHighlight.BOX, false);
        Facts.Entities pack = new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2.9),
                new Facts.SeenEntity(2, Facts.SeenEntity.NAME_TAG, "[Lv100] Voidling Extremist 8M❤", 3, 67, 3, 0.5, 2),
                new Facts.SeenEntity(3, Facts.SeenEntity.MOB, null, 6, 64, 6, 0.6, 2.9),
                new Facts.SeenEntity(4, Facts.SeenEntity.NAME_TAG, "[Lv100] Enderman 9k❤", 6, 67, 6, 0.5, 2)));
        harness.accept(pack);
        assertEquals(List.of(), harness.services().worldShapes().shapes());
        settings.set(MobHighlight.NAMES, "voidling extremist, shadow assassin");
        harness.accept(pack);
        assertEquals(1, harness.services().worldShapes().shapes().size());
    }

    @Test
    void highlightFiltersFollowEditsAndClearWithoutAnotherMobUpdate() {
        Settings settings = harness.kernel().services().get(Settings.class);
        var pack = new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2),
                new Facts.SeenEntity(2, Facts.SeenEntity.NAME_TAG, "[Lv15] Zombie 200/200❤", 3, 66, 3, 0, 0)));
        settings.set(MobHighlight.NAMES, " Enderman, ZOMB ");
        harness.accept(pack);
        assertEquals(1, harness.services().worldShapes().shapes().size());
        settings.set(MobHighlight.NAMES, "Enderman");
        harness.accept(pack);
        assertEquals(List.of(), harness.services().worldShapes().shapes());
        settings.set(MobHighlight.NAMES, "Zombie");
        harness.accept(pack);
        assertEquals(1, harness.services().worldShapes().shapes().size());
        settings.set(MobHighlight.NAMES, " , ");
        assertEquals(List.of(), harness.services().worldShapes().shapes());
    }

    @Test
    void slayerHudShowsShortBossHealth() {
        assertEquals("2.4M", SlayerTracker.shortNumber(2_400_000));
        assertEquals("950", SlayerTracker.shortNumber(950));
        assertEquals("15k", SlayerTracker.shortNumber(15_000));
    }

    @Test
    void dropsArePricedAndQuestsCost() {
        harness.kernel().services().get(Settings.class).set(SlayerTracker.SPAWN_ALERT, false);
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph IV", "Slay the boss!"));
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        assertEquals(Optional.of(-50_000L), values.get(SlayerProfit.PROFIT_SESSION));
        harness.accept(chat("VERY RARE DROP! (2x Foul Flesh) (+150% ✯ Magic Find)"));
        assertEquals(Optional.of("Foul Flesh ×2 50k"), values.get(SlayerProfit.LAST_DROP));
        assertEquals(List.of(), lines, "below the alert value");
        harness.accept(chat("CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)"));
        assertEquals(Optional.of(18_200_000L), values.get(SlayerProfit.PROFIT_SESSION));
        harness.ticks(1);
        assertEquals(List.of("Scythe Blade 18.2M"), lines);
        harness.accept(sidebar());
        now = now.plusSeconds(60);
        harness.accept(chat("RARE DROP! (Scythe Blade)"));
        assertEquals(Optional.of(18_200_000L), values.get(SlayerProfit.PROFIT_SESSION), "no quest, long after the kill");
    }

    @Test
    void questCosts() {
        assertEquals(java.util.OptionalLong.of(150_000), SlayerProfit.questCost("Inferno Demonlord IV"));
        assertEquals(java.util.OptionalLong.of(100_000), SlayerProfit.questCost("Revenant Horror V"));
        assertEquals(java.util.OptionalLong.empty(), SlayerProfit.questCost("Sven Packmaster IX"));
    }

    @Test
    void minibossAlertOncePerMobDuringAQuest() {
        Facts.Entities mini = new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(5, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2.9),
                tag(6, "[Lv420] Voidcrazed Maniac 1.2M❤", 67)));
        harness.accept(mini);
        assertEquals(List.of(), harness.alerts(), "no quest");
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph IV", "(100/5,000) Combat XP"));
        harness.accept(mini);
        harness.accept(mini);
        assertEquals(List.of("sound PING"), harness.alerts());
        assertEquals(List.of("Voidcrazed Maniac"), lines);
    }

    @Test
    void bossPhaseFromItsTags() {
        assertEquals(Optional.of("12 hits"), BossHighlight.phase(List.of("☠ Voidgloom Seraph 12 Hits", "02:41")));
        assertEquals(Optional.of("ASHEN"), BossHighlight.phase(List.of("ASHEN ♨8", "☠ Inferno Demonlord 20M❤")));
        assertEquals(Optional.empty(), BossHighlight.phase(List.of("02:41")));
    }

    @Test
    void damagePerSecondAndTimeToKill() {
        harness.accept(bossNear("Me", "10M"));
        now = now.plusSeconds(1);
        harness.accept(bossNear("Me", "8M"));
        assertEquals(Optional.empty(), values.get(BossHighlight.DPS), "not enough time yet");
        now = now.plusSeconds(1);
        harness.accept(bossNear("Me", "6M"));
        assertEquals(Optional.of(2_000_000L), values.get(BossHighlight.DPS));
        assertEquals(Optional.of(3L), values.get(BossHighlight.TIME_TO_KILL));
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(Optional.empty(), values.get(BossHighlight.DPS));
    }

    @Test
    void tieredHitShieldAndPossessiveOwner() {
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                tag(21, "[Lv655] ☠ Voidgloom Seraph IV 94 Hits", 67.4),
                tag(23, "Me's SLAYER BOSS", 66.8))));
        assertEquals("94 hits", values.get(BossHighlight.PHASE).orElseThrow());
        assertEquals("Voidgloom Seraph", harness.session().mobs().ownBoss().orElseThrow().name());
    }

    /** The stack as recorded on 2026-12-14: Hypixel's own icon and no skull. */
    @Test
    void liveBossTagWithoutASkullIsYourBoss() {
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                tag(21, "[Lv393] \uE078 Voidgloom Seraph II 30 Hits", 67.4),
                tag(22, "03:59", 67.1), tag(23, "Me's SLAYER BOSS", 66.8))));
        assertEquals("30 hits", values.get(BossHighlight.PHASE).orElseThrow());
    }

    @Test
    void compactRngAndRenamedBossesKeepTheirQuestKeys() {
        harness.accept(sidebar("Slayer Quest", "Atoned Horror V", "(1,000/10k) Combat XP"));
        assertEquals(Optional.of("Revenant Horror V"), values.get(SlayerTracker.BOSS));
        assertEquals(Optional.of(9000L), values.get(SlayerTracker.XP_LEFT));
        meterMenu("Revenant Horror RNG Meter", "Slayer XP: 1.5k/2M");
        assertEquals(Optional.of("1,500/2,000,000 XP"), values.get(SlayerRng.XP));
        harness.accept(sidebar("Slayer Quest", "Conjoined Brood V"));
        assertEquals(Optional.of("Tarantula Broodfather V"), values.get(SlayerTracker.BOSS));
        // The sidebar's name for the tier V wolf has not been recorded: both spellings are one quest.
        for (String name : List.of("Packmaster Soul V", "Sven Packmaster V")) {
            harness.accept(sidebar("Slayer Quest", name));
            assertEquals(Optional.of("Sven Packmaster V"), values.get(SlayerTracker.BOSS));
        }
        assertEquals(java.util.OptionalLong.of(100_000), SlayerProfit.questCost("Sven Packmaster V"));
        harness.accept(sidebar("Slayer Quest", "Bloodfiend IV"));
        assertEquals(Optional.of("Riftstalker Bloodfiend IV"), values.get(SlayerTracker.BOSS));
    }

    @Test
    void npcSlayerDrop() {
        harness.prices().valuation(Valuation.NPC).npc("FOUL_FLESH", 20);
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph IV", "Slay the boss!"));
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        harness.accept(chat("VERY RARE DROP! (2x Foul Flesh) (+150% ✯ Magic Find)"));
        assertEquals(Optional.of("Foul Flesh ×2 40 NPC"), values.get(SlayerProfit.LAST_DROP));
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV"));
        meterMenu("Revenant Horror RNG Meter", "Slayer XP: 8,500/10,000");
        assertEquals(Optional.of("Scythe Blade"), values.get(SlayerRng.DROP));
        harness.prices().npc("SCYTHE_BLADE", 50);
        meterMenu("Revenant Horror RNG Meter", "Slayer XP: 8,600/10,000");
        assertEquals(Optional.of("Scythe Blade 50 NPC"), values.get(SlayerRng.DROP));
    }

    @Test
    void lineToYourBossOnlyWhenAsked() {
        var view = new OpenView();
        harness.services().setVisibleBlocks(view);
        harness.accept(bossNear("Me", "2.4M"));
        assertEquals(1, harness.services().worldShapes().shapes().size());
        harness.kernel().services().get(Settings.class).set(BossHighlight.LINE, true);
        harness.accept(bossNear("Me", "2.3M"));
        assertTrue(harness.services().worldShapes().shapes().stream().anyMatch(Shape.Lead.class::isInstance));
        view.wall = true;
        harness.accept(bossNear("Me", "2.2M"));
        assertTrue(harness.services().worldShapes().shapes().stream().noneMatch(Shape.Lead.class::isInstance),
                "the near end would point at a boss behind a wall");
    }

    @Test
    void rareRoamersAreOutlinedOnTheirIslandOnly() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(BossHighlight.BOX, false);
        var ghoul = new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2),
                new Facts.SeenEntity(2, Facts.SeenEntity.NAME_TAG, "[Lv65] \uE084 Golden Ghoul 20,000/20,000❤", 3, 66, 3, 0, 0),
                new Facts.SeenEntity(3, Facts.SeenEntity.MOB, null, 6, 64, 6, 0.6, 2),
                new Facts.SeenEntity(4, Facts.SeenEntity.NAME_TAG, "[Lv30] Crypt Ghoul 2k❤", 6, 66, 6, 0, 0)));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        harness.accept(ghoul);
        assertEquals(1, harness.services().worldShapes().shapes().size());
        settings.set(MobHighlight.RARE, false);
        harness.accept(ghoul);
        assertEquals(List.of(), harness.services().worldShapes().shapes());
        settings.set(MobHighlight.RARE, true);
        harness.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "combat_3", null));
        harness.accept(ghoul);
        assertEquals(List.of(), harness.services().worldShapes().shapes());
    }

    @Test
    void cleanupHidesUnhurtMobsEvenWhereMobTypesWouldRewriteThem() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(
                "combat.slayer_cleanup.enabled", false), true);
        settings.set(MobTypes.TAGS, true);
        settings.set(SlayerCleanup.WHEN, "quest");
        harness.kernel().features().refresh();
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        harness.accept(sidebar("Slayer Quest", "Revenant Horror IV", "(100/5,000) Combat XP"));
        String name = "[Lv1] \uE084 Graveyard Zombie 100/100❤";
        var zombie = new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2),
                new Facts.SeenEntity(2, Facts.SeenEntity.NAME_TAG, name, 3, 66, 3, 0, 0)));
        var tag = new io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag(2, name, List.of(
                new io.github.maltenn.skyblockultimate.api.world.NameTagText.Span(name, 1, false)));
        harness.accept(zombie);
        var before = harness.services().nameTagText().edit(tag);
        assertTrue(before.isPresent() && !before.get().hidden(), "mob types writes this one: " + before);
        settings.set(SlayerCleanup.FULL_NAMES, true);
        harness.accept(zombie);
        assertTrue(harness.services().nameTagText().edit(tag).orElseThrow().hidden());
    }
}
