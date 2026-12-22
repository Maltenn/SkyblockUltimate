package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TitleShown;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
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
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftDanceTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now = 1000;
    private int watches;

    @BeforeEach void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) {
                if (!ids.contains("minecraft:entity.player.burp")) return () -> {};
                watches++;
                return () -> watches--;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
        area("Mirrorverse");
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    private void island(String name) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
    }

    private void title(String text) {
        now += 1000;
        game.kernel().events().post(new TitleShown(text, true, now));
    }

    private void sound(String id) {
        game.kernel().events().post(new SoundHeard("minecraft:" + id, .3f, .2f, new Vec3(0, 0, 0), false, now));
    }

    private List<Map<String, Object>> events(Id id) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(id, seen::add);
        return seen;
    }

    private void absent() {
        for (var key : List.of(RiftDance.STATE, RiftDance.BEST, RiftDance.ATTEMPTS, RiftDance.STEP,
                RiftDance.NOW, RiftDance.NEXT, RiftDance.BEAT, RiftDance.TOTAL, RiftDance.CARD))
            assertTrue(values.get(key).isEmpty(), key.toString());
        assertEquals(0, watches);
    }

    private RenderLimits.Local local() { return game.services().renderLimits().current().local(); }

    private String frame() {
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @Test void titlesGoOnlyWhileTheCardShowsThem() {
        assertTrue(local().titles().isEmpty());
        title("Stand!");
        assertTrue(local().titles().isEmpty(), "the card has not been drawn yet");
        String folded = frame();
        assertTrue(folded.contains("Stand"), "a folded card must show the move the title would: " + folded);
        var shown = local().titles().stream().map(Pattern::compile).toList();
        for (String text : List.of("Stand!", "Sneak + Jump!", "It's happening!", "Keep it up!"))
            assertTrue(RenderPlan.hidesTitle(shown, text, ""), text);
        assertFalse(RenderPlan.hidesTitle(shown, "Your server restarts soon", ""));
        settings.set(RiftDance.HIDE_TITLE, false);
        assertTrue(local().titles().isEmpty());
        settings.set(RiftDance.HIDE_TITLE, true);
        assertFalse(local().titles().isEmpty());
        settings.set(RiftDance.HUD, false);
        frame();
        assertTrue(local().titles().isEmpty(), "no card, so the title stays");
        settings.set(RiftDance.HUD, true);
        title("Jump!");
        frame();
        assertFalse(local().titles().isEmpty());
        area("Wyld Woods");
        assertTrue(local().titles().isEmpty());
    }

    @Test void othersGoOnlyInsideTheRoom() {
        var feet = new Vec3[] {new Vec3(-240, 33, -106)};
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet[0]); }
        });
        game.ticks(10);
        assertTrue(local().players().isEmpty());
        feet[0] = new Vec3(-264, 33, -106);
        game.ticks(10);
        assertEquals(Set.of(RiftDance.ROOM), local().players());
        settings.set(RiftDance.HIDE_PLAYERS, false);
        assertTrue(local().players().isEmpty());
        settings.set(RiftDance.HIDE_PLAYERS, true);
        feet[0] = new Vec3(-240, 33, -106);
        game.ticks(10);
        assertTrue(local().players().isEmpty());
        feet[0] = new Vec3(-264, 33, -106);
        game.ticks(10);
        island("hub");
        assertEquals(RenderLimits.Local.NONE, local());
    }

    @Test void gatedAndReleased() {
        title("Stand!");
        assertEquals(1, watches);
        area("Wyld Woods");
        title("Move!");
        absent();
        island("hub");
        area("Mirrorverse");
        title("Jump!");
        absent();
    }

    @Test void subtitlesAndRecordedTitlesShareTheSameAttempt() {
        var starts = events(RiftDance.START);
        var fails = events(RiftDance.FAIL);
        var learned = events(RiftDance.LEARNED_EVENT);
        title("It's happening!");
        game.accept(new Facts.Title(GameText.of("Sneak + Jump!"), false));
        title("Keep it up!");
        title("Stand!");
        assertEquals("dancing", values.get(RiftDance.STATE).orElseThrow());
        assertEquals("Stand", values.get(RiftDance.NOW).orElseThrow());
        assertEquals(2L, values.get(RiftDance.STEP).orElseThrow());
        assertEquals(List.of(Map.of("attempt", 1L)), starts);
        assertTrue(learned.isEmpty());
        title("Sneak + Jump!");
        assertEquals(List.of(Map.of("step", 2L, "attempt", 1L)), fails);
        assertEquals(2, starts.size());
        assertEquals(1, learned.size());
        assertEquals(1L, values.get(RiftDance.STEP).orElseThrow());
        assertEquals("Stand", values.get(RiftDance.NEXT).orElseThrow());
        assertEquals(List.of("Stand"), values.get(RiftDance.CARD).orElseThrow().ahead());
        settings.set(RiftDance.AHEAD, 0L);
        assertTrue(values.get(RiftDance.CARD).orElseThrow().ahead().isEmpty());
        settings.set(RiftDance.HUD, false);
        assertTrue(values.get(RiftDance.CARD).isEmpty());
        assertEquals("Sneak + Jump", values.get(RiftDance.NOW).orElseThrow());
    }

    @Test void soundsNeverAdvanceAndBurpStops() {
        var failures = events(RiftDance.FAIL);
        title("Move!");
        sound("block.note_block.bass");
        assertEquals(Tone.SUCCESS, values.get(RiftDance.CARD).orElseThrow().tone());
        assertEquals(1L, values.get(RiftDance.STEP).orElseThrow());
        now += 500;
        game.ticks(2);
        assertEquals(.5f, values.get(RiftDance.CARD).orElseThrow().remaining());
        settings.set(RiftDance.SOUNDS, false);
        assertEquals(0, watches);
        sound("entity.player.burp");
        assertTrue(failures.isEmpty());
        settings.set(RiftDance.SOUNDS, true);
        settings.set(RiftDance.ALERT_FAIL, true);
        sound("entity.player.burp");
        assertEquals("failed", values.get(RiftDance.STATE).orElseThrow());
        assertEquals("Back to start", values.get(ValueKey.of("sbu.alert.title", String.class)).orElseThrow());
        assertEquals(1, failures.size());
        assertEquals(0, watches);
        game.ticks(40);
        assertTrue(values.get(RiftDance.CARD).isEmpty());
    }

    @Test void twoQuietEndsAndNoPhantomThirdAttempt() {
        var done = events(RiftDance.DONE);
        for (int i = 0; i < 2; i++) {
            title("Stand!");
            title("Punch!");
            now += 3100;
            game.ticks(2);
            assertEquals(0, watches);
            assertEquals(i, done.size());
        }
        assertEquals("done", values.get(RiftDance.STATE).orElseThrow());
        assertEquals(2L, values.get(RiftDance.ATTEMPTS).orElseThrow());
        assertEquals("Stand|Punch", settings.get(RiftDance.LEARNED));
    }

    @Test void learningDisabled() {
        settings.set(RiftDance.LEARN, false);
        title("Move!");
        title("Punch!");
        sound("entity.player.burp");
        assertEquals("", settings.get(RiftDance.LEARNED));
        assertTrue(values.get(RiftDance.TOTAL).isEmpty());
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (id == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    @Test void alphaLearnsUnderItsOwnName() {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        title("Move!");
        sound("entity.player.burp");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("⏣ Mirrorverse"), GameText.of("alpha.hypixel.net"))));
        title("Jump!");
        sound("entity.player.burp");
        assertEquals("Apple=Move\nalpha-Apple=Jump", settings.get(RiftDance.LEARNED));
    }

    @Test void profilesKeepSeparatePredictionsAndBest() {
        profile(1);
        title("Move!");
        title("Jump!");
        sound("entity.player.burp");
        profile(2);
        assertEquals(0L, values.get(RiftDance.BEST).orElseThrow());
        assertTrue(values.get(RiftDance.TOTAL).isEmpty());
        title("Stand!");
        sound("entity.player.burp");
        profile(1);
        title("Move!");
        assertEquals("Jump", values.get(RiftDance.NEXT).orElseThrow());
        assertEquals(2L, values.get(RiftDance.BEST).orElseThrow());
    }
}
