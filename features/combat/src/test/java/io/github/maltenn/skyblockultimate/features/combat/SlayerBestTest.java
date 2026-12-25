package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerBestTest {
    private static final Id CARD = Id.of("combat.slayer_best");
    private static final Id SLAYER = Id.of("combat.slayer");
    private static final Id HEADS = Id.of("combat.void_heads");
    private static final String KILL = "NICE! SLAYER BOSS SLAIN!";
    private static final String PROGRESS = "12/100 Combat XP";
    private static final Setting<Boolean> ENABLED = Setting.toggle("combat.slayer_best.enabled", true);
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    private void start(String island) {
        var ids = island.equals("combat_3") ? Set.of(SLAYER, CARD, HEADS) : Set.of(SLAYER, CARD);
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> ids.contains(f.id())).toList()));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
        game.kernel().settings().set(SlayerTracker.SPAWN_ALERT, false);
        game.kernel().settings().set(SlayerBest.EVERY_KILL, true);
        game.kernel().settings().set(SlayerBest.SOUND, true);
        game.showEveryCard();
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void sidebar(String progress) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of("Revenant Horror IV"), GameText.of(progress))));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false, List.of()));
    }

    private List<Map<String, Object>> listen(String trigger) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("slayer.fight_" + trigger), events::add);
        return events;
    }

    private static Facts.SeenEntity tag(int id, String name, double y) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.NAME_TAG, name, 10, y, 10, 0.5, 1.975);
    }

    private void boss(String player, String timer) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(20, Facts.SeenEntity.MOB, null, 10, 64, 10, 0.6, 2.9),
                tag(21, "☠ Revenant Horror 1M❤", 67.4), tag(22, timer, 67.1),
                tag(23, "Spawned by: " + player, 66.8))));
    }

    private void fight(long millis) {
        chat("SLAYER QUEST STARTED!");
        sidebar(PROGRESS);
        now = now.plusSeconds(20);
        sidebar(SlayerTracker.SLAY);
        now = now.plusMillis(millis);
        chat(KILL);
    }

    @Test
    void questAndFightTimesAreIndependent() {
        start("hub");
        var starts = listen("started");
        var ends = listen("ended");
        var records = listen("record");
        chat("SLAYER QUEST STARTED!");
        sidebar(PROGRESS);
        boss("Other", "02:10");
        assertTrue(starts.isEmpty());
        now = now.plusSeconds(20);
        boss("Me", "03:00");
        assertEquals(List.of(Map.of("boss", "Revenant Horror", "tier", 4, "clean", true)), starts);
        now = now.plusSeconds(1);
        sidebar(SlayerTracker.SLAY);
        now = now.plusMillis(40200);
        game.ticks(4);
        assertEquals(41.2, values.get(SlayerBest.FIGHT_SECONDS).orElseThrow());
        game.kernel().events().post(new MobDied(20, "Revenant Horror", OptionalLong.empty(), List.of(), true));
        now = now.plusMillis(300);
        chat(KILL);
        assertEquals(41.2, values.get(SlayerBest.FIGHT_LAST).orElseThrow());
        assertTrue(values.get(SlayerBest.FIGHT_SECONDS).isEmpty());
        assertEquals(61L, values.get(SlayerTracker.AVERAGE).orElseThrow());
        assertEquals(41.2, ends.getFirst().get("seconds"));
        assertEquals(false, ends.getFirst().get("record"));
        assertTrue(records.isEmpty());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        assertEquals("Fight 41.2s · quest 1:01", values.get(Id.of("sbu.alert.line")).orElseThrow());

        fight(34500);
        assertEquals(true, values.get(SlayerBest.FIGHT_RECORD).orElseThrow());
        assertEquals(-6.7, values.get(SlayerBest.FIGHT_DELTA).orElseThrow());
        assertEquals(41.2, records.getFirst().get("previous"));
        assertTrue(game.alerts().contains("sound LEVEL_UP"));
        assertTrue(game.alerts().stream().anyMatch(a -> a.endsWith("Revenant Horror IV 34.5s, new best (−6.7s)")));
        assertTrue(game.hovers().getFirst().contains("41.2s · 2026-12-14"));
        int alerts = game.alerts().size();
        fight(44100);
        assertEquals(alerts, game.alerts().size());
        assertEquals("Fight 44.1s · best 34.5s (+9.6s) · quest 1:04", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(false, values.get(SlayerBest.FIGHT_RECORD).orElseThrow());
        assertEquals(1, records.size());
        assertEquals(3, starts.size());
        sidebar(PROGRESS);
        assertEquals(39.9, values.get(SlayerBest.FIGHT_AVERAGE).orElseThrow());
    }

    @Test
    void joiningOrEnablingMidFightNeverEarnsARecord() {
        start("hub");
        fight(41000);
        sidebar(PROGRESS);
        sidebar(SlayerTracker.SLAY);
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertFalse(game.hud().widgets().contains(CARD));
        assertTrue(values.published().stream().noneMatch(id -> id.value().startsWith("slayer.fight_")));
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        assertFalse(values.get(SlayerBest.FIGHT_CLEAN).orElseThrow());
        now = now.plusSeconds(2);
        chat(KILL);
        assertTrue(values.get(SlayerBest.FIGHT_DELTA).isEmpty());
        assertEquals("Fight ~2s · start not seen", values.get(Id.of("sbu.alert.line")).orElseThrow());
        sidebar(PROGRESS);
        assertEquals(41.0, values.get(SlayerBest.FIGHT_BEST).orElseThrow());
        assertEquals(41.0, values.get(SlayerBest.FIGHT_AVERAGE).orElseThrow());
    }

    @Test
    void profileIdSwitchesTheActualTracker() {
        start("hub");
        String first = "Profile ID: 11111111-1111-1111-1111-111111111111";
        chat("You are playing on profile: Apple");
        chat(first);
        fight(12300);
        sidebar(PROGRESS);
        chat("You are playing on profile: Banana");
        assertTrue(values.get(SlayerBest.FIGHT_BEST).isEmpty());
        chat("Profile ID: 22222222-2222-2222-2222-222222222222");
        sidebar("13/100 Combat XP");
        assertTrue(values.get(SlayerBest.FIGHT_BEST).isEmpty());
        fight(9000);
        chat("You are playing on profile: Apple");
        chat(first);
        sidebar(PROGRESS);
        assertEquals(12.3, values.get(SlayerBest.FIGHT_BEST).orElseThrow());
    }

    @Test
    void firstAndIdenticalResultsGetTheFullIdleWindow() {
        start("hub");
        for (int i = 0; i < 2; i++) {
            fight(1200);
            assertTrue(frame().containsKey(CARD));
            assertTrue(game.hud().happening(CARD));
            game.ticks(HudWidget.IDLE_SECONDS * 20);
            frame();
            assertFalse(game.hud().happening(CARD));
        }
    }

    @Test
    void settingsAndCancellationApplyDuringPlay() {
        start("hub");
        var settings = game.kernel().settings();
        settings.set(SlayerBest.ANNOUNCE_FIRST, true);
        fight(5000);
        assertEquals(1, game.alerts().size());
        assertTrue(game.alerts().getFirst().endsWith("Revenant Horror IV 5.0s, first fight"));
        settings.set(SlayerBest.ANNOUNCE, false);
        fight(4000);
        settings.set(SlayerBest.EVERY_KILL, false);
        fight(6000);
        assertEquals(1, game.alerts().size());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        settings.set(SlayerBest.ANNOUNCE, true);
        settings.set(SlayerBest.SOUND, false);
        fight(3000);
        assertTrue(game.alerts().getLast().contains("Revenant Horror IV 3.0s, new best"));
        assertFalse(game.alerts().contains("sound LEVEL_UP"));
        sidebar(PROGRESS);
        boss("Me", "02:10");
        assertFalse(values.get(SlayerBest.FIGHT_CLEAN).orElseThrow());
        chat("SLAYER QUEST FAILED!");
        assertTrue(values.get(SlayerBest.FIGHT_SECONDS).isEmpty());
        sidebar("13/100 Combat XP");
        sidebar(SlayerTracker.SLAY);
        assertTrue(frame().containsKey(CARD));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        now = now.plusSeconds(6);
        game.ticks(4);
        assertTrue(values.get(SlayerBest.FIGHT_SECONDS).isEmpty());
        chat(KILL);
        assertEquals(3.0, values.get(SlayerBest.FIGHT_LAST).orElseThrow());
    }

    private Map<Id, Rect> frame() {
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1),
                Map.of(VanillaElement.SIDEBAR, new Rect(900, 100, 280, 200)), null);
        return game.hud().drawnRects();
    }

    @Test
    void measuresStackWithAndWithoutHeads() {
        start("combat_3");
        game.hud().preview(Set.of(CARD, HEADS, SLAYER));
        var rects = frame();
        assertTrue(rects.keySet().containsAll(Set.of(CARD, HEADS, SLAYER)), rects.toString());
        assertTrue(rects.get(SLAYER).bottom() <= rects.get(HEADS).y(), rects.toString());
        assertTrue(rects.get(HEADS).bottom() <= rects.get(CARD).y(), rects.toString());
        game.kernel().settings().set(Setting.toggle("combat.void_heads.enabled", true), false);
        game.kernel().features().refresh();
        var pair = frame();
        assertTrue(pair.get(SLAYER).bottom() <= pair.get(CARD).y(), pair.toString());
        game.kernel().settings().set(SlayerBest.HUD, false);
        assertFalse(frame().containsKey(CARD));
    }

    @Test
    void theQuestTimeSurvivesAWarp() {
        start("hub");
        String id = "11111111-1111-1111-1111-111111111111";
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + id);
        chat("SLAYER QUEST STARTED!");
        sidebar(PROGRESS);
        now = now.plusSeconds(60);
        game.warp("mini2A", "hub", "Apple", id);
        sidebar(PROGRESS);
        now = now.plusSeconds(10);
        sidebar(SlayerTracker.SLAY);
        now = now.plusSeconds(20);
        chat(KILL);
        assertEquals("Fight 20.0s · quest 1:30", values.get(Id.of("sbu.alert.line")).orElseThrow());
    }

    private String command(String line) {
        return game.services().modCommands().run(line).text();
    }

    @Test
    void oneRecordCanBeForgotten() {
        start("hub");
        fight(40_000);
        assertEquals("Fastest fights: Revenant IV 40.0s", command("bosses"));
        assertEquals("No record for Revenant Horror V.", command("bosses forget revenant 5"));
        assertEquals("Forgot the record for Revenant Horror IV.", command("bosses forget revenant 4"));
        assertEquals("No boss records yet.", command("bosses"));
        now = now.plusSeconds(60);
        fight(50_000);
        assertEquals("Fastest fights: Revenant IV 50.0s", command("bosses"));
    }

    private void noQuest() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 Graveyard"))));
    }

    /** SkyHanni #59f659cf: the sidebar has no quest while the boss is in its cocoon, then the same boss is back. */
    @Test
    void aCocoonedBossIsNotANewBoss() {
        start("hub");
        List<Map<String, Object>> spawns = new ArrayList<>();
        game.services().triggers().listen(Id.of("slayer.boss_spawned"), spawns::add);
        chat("SLAYER QUEST STARTED!");
        sidebar(PROGRESS);
        now = now.plusSeconds(20);
        sidebar(SlayerTracker.SLAY);
        assertEquals(1, spawns.size());
        now = now.plusSeconds(10);
        chat("  YOU COCOONED YOUR SLAYER BOSS");
        noQuest();
        now = now.plusMillis(6500);
        game.ticks(120);
        sidebar(SlayerTracker.SLAY);
        assertEquals(1, spawns.size());
        now = now.plusSeconds(4);
        chat(KILL);
        assertEquals(20.5, values.get(SlayerBest.FIGHT_LAST).orElseThrow());
        assertEquals(1, tracker().total("kills"));

        // Auto-Slayer: the next boss is a new one, however soon it comes.
        sidebar(PROGRESS);
        sidebar(SlayerTracker.SLAY);
        assertEquals(2, spawns.size());
        // Without a cocoon a boss that comes back is told again.
        noQuest();
        sidebar(SlayerTracker.SLAY);
        assertEquals(3, spawns.size());
    }

    private io.github.maltenn.skyblockultimate.api.track.Tracker tracker() {
        return game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class).tracker(SlayerTracker.TRACKER);
    }
}
