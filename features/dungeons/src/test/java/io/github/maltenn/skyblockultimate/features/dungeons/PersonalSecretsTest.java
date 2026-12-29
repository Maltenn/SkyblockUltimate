package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import static io.github.maltenn.skyblockultimate.features.dungeons.PersonalSecrets.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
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
import java.util.OptionalLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class PersonalSecretsTest {
    private static final String SCORE = "Team Score: 287 (S)";
    private final List<Map<String, Object>> found = new ArrayList<>();
    private final List<Map<String, Object>> results = new ArrayList<>();
    private long now = 10000;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(PersonalSecrets.SUMMARY_CHAT, true);
        game.services().triggers().listen(Id.of("dungeon.secret_found"), found::add);
        game.services().triggers().listen(Id.of("dungeon.my_secrets_final"), results::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void start(String floor, int time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: " + time + "s"))));
    }

    private void team(int count) {
        game.accept(tab("10", count, 0, 0));
        game.ticks(5);
    }

    private void click(String block) {
        var target = new SeenEntity(200, SeenEntity.BLOCK, "minecraft:" + block, 0, 64, 3, 1, 1);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(target)));
        var item = new SkyblockItem("TEST", Optional.of("one"), "", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.kernel().events().post(new ItemUsed(item, new Vec3(.5, 64.5, .5), new Vec3(0, 0, 1), 0));
    }

    private void row(String text, Tone tone) {
        assertTrue(DungeonRun.content(values).toString().contains(Ui.row("Your secrets", text, tone).toString()));
    }

    @Test
    void liveThenSummary() {
        start("F7", 5);
        team(0);
        assertFalse(DungeonRun.content(values).toString().contains("Your secrets"), "only while the details key is held");
        values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED).set(true);
        row("~0", Tone.SUCCESS);
        assertTrue(values.get(MY_SHARE).isEmpty());
        click("chest");
        team(2);
        row("~1 · 50% of team", Tone.SUCCESS);
        click("trapped_chest");
        game.accept(chat("This chest has already been searched!"));
        team(3);
        team(4);
        row("~1 · 25% of team", Tone.NEUTRAL);
        assertEquals(1L, values.get(MY_SECRETS).orElseThrow());
        assertEquals(3L, values.get(OTHERS).orElseThrow());
        assertEquals(2.0, values.get(FAIR).orElseThrow());
        assertEquals(4, found.size());
        assertEquals(Map.of("team", 1L, "kind", "click_chest", "mine", "true"), found.getFirst());
        assertEquals(Map.of("team", 4L, "kind", "unknown", "mine", "false"), found.getLast());
        game.accept(chat(SCORE));
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        assertTrue(results.isEmpty());
        game.accept(chat("    Secrets Found: 3 (NEW RECORD!)"));
        game.accept(chat(SCORE));
        game.accept(chat("Secrets Found: 4"));
        game.ticks(110);
        assertEquals(List.of(Map.of("floor", "F7", "team", 4L, "secrets", 3L, "party", 2L,
                "source", "hypixel", "share", 75L, "best", "false")), results);
        assertEquals(2L, values.get(ERROR).orElseThrow());
        assertEquals(1L, values.get(OTHERS).orElseThrow());
        assertEquals(List.of("chat [SBU] Secrets: you 3 of 4 (75%) · F7 average 3.0"), game.alerts());
        row("3 · 75% of team", Tone.SUCCESS);
        settings.set(HUD, false);
        assertFalse(DungeonRun.content(values).toString().contains("Your secrets"));
        leave();
        assertTrue(values.get(MY_SECRETS).isEmpty());
        assertTrue(values.get(TEAM).isEmpty());
    }

    private void leave() {
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
    }

    @Test
    void leavingAfterScoreSavesOnceAndReentryRestoresHistory() {
        start("F5", 4);
        team(0);
        click("chest");
        team(1);
        game.accept(chat(SCORE));
        leave();
        game.ticks(110);
        assertEquals(1, results.size());
        assertEquals(1L, results.getFirst().get("secrets"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        assertEquals(1L, values.get(LAST).orElseThrow());
        assertEquals(1L, values.get(SESSION).orElseThrow());
        start("F5", 2);
        assertEquals(1L, values.get(BEST).orElseThrow());
    }

    @Test
    void estimateAfterFiveSeconds() {
        start("F5", 10);
        team(2);
        click("chest");
        team(3);
        game.accept(chat(SCORE));
        game.ticks(99);
        assertTrue(results.isEmpty());
        now += 5000;
        game.ticks(1);
        assertEquals("estimate", results.getFirst().get("source"));
        assertEquals(1L, values.get(LAST).orElseThrow());
        assertTrue(values.get(ERROR).isEmpty());
        assertTrue(game.alerts().contains("chat [SBU] Secrets: you ~1 of 3 (33%) · F5 average 1.0"));
        game.accept(chat("Secrets Found: 2"));
        assertEquals(1, results.size());
    }

    @Test
    void resetsAndProfiles() {
        settings.set(SUMMARY_CHAT, false);
        settings.set(PB_ALERT, true);
        profile(1);
        start("F7", 10);
        team(5);
        start("F7", 1);
        assertTrue(values.get(TEAM).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        team(4);
        game.accept(chat("Secrets Found: 2"));
        start("M7", 1);
        assertTrue(values.get(BEST).isEmpty());
        assertEquals(2L, values.get(LAST).orElseThrow());
        team(7);
        game.accept(chat("Secrets Found: 6"));
        start("F7", 2);
        assertEquals(2L, values.get(BEST).orElseThrow());
        team(6);
        game.accept(chat("Secrets Found: 5"));
        assertEquals(3.5, values.get(AVG).orElseThrow());
        assertEquals(13L, values.get(SESSION).orElseThrow());
        assertEquals(3, results.size());
        assertEquals("true", results.getLast().get("best"));
        assertEquals(List.of("sound LEVEL_UP"), game.alerts());
        profile(2);
        assertTrue(values.get(BEST).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        assertEquals(0L, values.get(SESSION).orElseThrow());
        profile(1);
        assertEquals(5L, values.get(BEST).orElseThrow());
        assertEquals(3.5, values.get(AVG).orElseThrow());
    }

    private void profile(int id) {
        game.accept(chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + id));
    }

    @Test
    void signalsAndAbandonment() {
        start("M5", 4);
        team(0);
        click("player_head");
        click("lever");
        settings.set(COUNT_LEVERS, false);
        click("lever");
        for (boolean hit : List.of(false, true)) {
            game.kernel().events().post(new MobDied(1, "Secret Bat", OptionalLong.empty(), List.of(), hit));
        }
        team(4);
        assertEquals(List.of("click_essence", "click_lever", "bat", "unknown"),
                found.stream().map(e -> e.get("kind")).toList());
        leave();
        assertTrue(results.isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void strictSummary() {
        for (String line : List.of("Party > Me: Secrets Found: 4", "Alex: Secrets Found: 4",
                "Secrets Found: 50%", "Secrets Found: 3,4", "Secrets Found: 3 extra")) {
            assertFalse(SUMMARY.compiled().matcher(line).find());
        }
        assertTrue(SUMMARY.compiled().matcher("  Secrets Found: 1,234").matches());
    }

    /** The tab list never showed a count: the summary still tells, and without it there is nothing to save. */
    @Test
    void anUnreadableTabListIsNoRunOfZero() {
        start("F7", 5);
        game.accept(chat(SCORE));
        game.accept(chat("Secrets Found: 7"));
        game.ticks(110);
        assertEquals(7L, results.getFirst().get("secrets"));
        assertEquals(7L, values.get(BEST).orElseThrow());
        assertTrue(values.get(TEAM).isEmpty());
        assertTrue(values.get(OTHERS).isEmpty());
        assertTrue(game.alerts().contains("chat [SBU] Secrets: you 7 · F7 average 7.0"), game.alerts().toString());
        start("F7", 1);
        start("F7", 9);
        game.accept(chat(SCORE));
        game.ticks(110);
        assertEquals(1, results.size());
        assertEquals(7.0, values.get(AVG).orElseThrow());
    }
}
