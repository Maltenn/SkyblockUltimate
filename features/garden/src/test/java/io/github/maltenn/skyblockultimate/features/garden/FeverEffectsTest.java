package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FeverEffects.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Drift;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Glow;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.core.render.ScreenEffectRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeverEffectsTest {
    private static final Setting<Boolean> FX = Setting.toggle("garden.fever_fx.enabled", false);
    private static final Setting<Boolean> TRACK = Setting.toggle("garden.crop_fever.enabled", true);
    private static final String PROFILE = "12345678-1234-1234-1234-123456789ab1";
    private final List<SoundChoice> sounds = new ArrayList<>();
    private Instant now = Instant.parse("2026-12-17T10:00:00Z");
    private ReplayHarness game;
    private ScreenEffectRegistry effects;
    private Settings settings;
    private Values values;

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = List.of(Id.of("garden.crop_fever"), Id.of("garden.fever_fx"));
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> ids.contains(f.id())).toList()));
        effects = game.services().screenEffects();
        effects.report(true);
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setOutput(new ClientOutput() {
            public void chat(String text) {}
            public void sound(Alerts.Sound cue) { fail("Unexpected fallback " + cue); }
            public boolean play(SoundChoice choice, double volume, Path file) {
                sounds.add(choice);
                return true;
            }
        });
        game.warp("mini1", "garden", "Apple", PROFILE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void begin() { chat(FarmEventPatterns.START.examples().getFirst()); }
    private void enable() { settings.set(FX, true); game.kernel().features().refresh(); assertEquals(1, effects.handles()); }
    private void advance(int seconds) { now = now.plusSeconds(seconds); game.ticks(20); }
    private void stopped() {
        assertSame(Glow.NONE, effects.current());
        assertNull(effects.takeDrift());
        assertFalse(values.get(ACTIVE).orElse(false));
    }

    @Test void offByDefaultAndEnablingMidRunDoesNotStart() {
        begin();
        assertEquals(0, effects.handles());
        enable();
        advance(1);
        stopped();
        assertTrue(sounds.isEmpty());
    }

    @Test void fadeEndsBeforeGraceAndMissingCure() {
        enable();
        begin();
        assertTrue(values.get(AVAILABLE).orElseThrow());
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertEquals(25, effects.current().percent());
        assertEquals(new Drift("minecraft:glistering_melon_slice", 12, 3), effects.takeDrift());
        assertNull(effects.takeDrift());
        assertEquals(List.of(SoundChoice.parse("game:minecraft:block.amethyst_block.chime 50%").orElseThrow()), sounds);
        advance(55);
        assertEquals(13, effects.current().percent());
        advance(5);
        assertTrue(values.get(CropFever.ACTIVE).orElseThrow());
        stopped();
        advance(4);
        stopped();
        assertEquals(1, sounds.size());
    }

    @Test void shortFeverAndLiveChangesDoNotRepeatStart() {
        enable();
        settings.set(AMOUNT, 4L);
        var icon = values.publish(FarmingRate.CROP_ICON);
        icon.set("minecraft:wheat");
        chat(FarmEventPatterns.START.examples().getFirst().replace("60", "6"));
        assertEquals(new Drift("minecraft:wheat", 4, 3), effects.takeDrift());
        icon.close();
        assertEquals(15, effects.current().percent());
        settings.set(STRENGTH, 60L);
        assertEquals(36, effects.current().percent());
        settings.set(GLOW, false);
        assertSame(Glow.NONE, effects.current());
        assertTrue(values.get(ACTIVE).orElseThrow());
        advance(3);
        stopped();
        settings.set(GLOW, true);
        assertEquals(18, effects.current().percent());
        assertNull(effects.takeDrift());
        assertEquals(1, sounds.size());
    }

    @Test void independentSwitchesAndRestart() {
        enable();
        settings.set(CROPS, false);
        settings.set(SOUND, "none");
        begin();
        assertNull(effects.takeDrift());
        assertEquals(25, effects.current().percent());
        settings.set(SOUND, "game:???");
        settings.set(GLOW, false);
        begin();
        stopped();
        assertTrue(sounds.isEmpty());
        settings.set(CROPS, true);
        settings.set(SOUND, "ping");
        begin();
        assertNotNull(effects.takeDrift());
        assertEquals(1, sounds.size());
        assertEquals(1, effects.handles());
    }

    @Test void cureAndDeathClearImmediately() {
        enable();
        begin();
        chat(FarmEventPatterns.END.examples().getFirst());
        stopped();
        begin();
        game.accept(new Facts.Chat(GameText.of("0/1086\u2764"), true));
        stopped();
    }

    @Test void disableEitherFeature() {
        enable();
        begin();
        assertEquals(25, effects.current().percent());
        settings.set(FX, false);
        game.kernel().features().refresh();
        stopped();
        assertEquals(0, effects.handles());
        enable();
        begin();
        assertEquals(25, effects.current().percent());
        settings.set(TRACK, false);
        game.kernel().features().refresh();
        stopped();
        int before = sounds.size();
        begin();
        stopped();
        assertEquals(before, sounds.size());
    }

    @Test void warpDoesNotReplayOrLeak() {
        enable();
        begin();
        game.warp("mini2", "hub", "Apple", PROFILE);
        stopped();
        assertEquals(0, effects.handles());
        game.warp("mini3", "garden", "Apple", PROFILE);
        stopped();
        assertEquals(1, effects.handles());
        assertEquals(1, sounds.size());
        advance(2);
        begin();
        assertEquals(25, effects.current().percent());
        assertNotNull(effects.takeDrift());
        assertEquals(2, sounds.size());
    }
}
