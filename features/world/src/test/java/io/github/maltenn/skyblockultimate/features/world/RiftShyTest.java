package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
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

class RiftShyTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now = 1000;
    private Look look = new Look(0, 0);
    private final List<Object> output = new ArrayList<>();
    private final List<Map<String, Object>> warnings = new ArrayList<>();
    private final List<Map<String, Object>> steals = new ArrayList<>();
    private final List<Map<String, Object>> dodges = new ArrayList<>();
    private final SeenEntity cue = tag(1, "Look away!", 4);

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<Look> look() { return Optional.ofNullable(look); }
        });
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
        profile(1);
        game.services().alerts().setOutput(new ClientOutput() {
            @Override public void chat(String text) { output.add(text); }
            @Override public void sound(Alerts.Sound sound) { output.add(sound); }
        });
        values.observe(Id.of("sbu.alert.title"), value -> value.ifPresent(output::add));
        game.services().triggers().listen(RiftShy.WARNING, warnings::add);
        game.services().triggers().listen(RiftShy.STOLE, steals::add);
        game.services().triggers().listen(RiftShy.DODGE, dodges::add);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (id == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void server(String id) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + id))));
    }

    private static SeenEntity tag(int id, String line, double z) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, line, 0, 66, z, .5, 2);
    }

    private void read(SeenEntity... stands) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(stands)));
    }

    private void change(long seconds) {
        game.services().triggers().fire(Id.of("world.rift_change"), Map.of("seconds", seconds, "left", 100L));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void outline(int color) {
        assertEquals(1, shapes().size());
        var mark = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(color, mark.argb());
        assertFalse(mark.throughWalls());
        assertFalse(mark.filled());
    }

    @Test
    void firstReadAndTurningBack() {
        read(cue);
        read(cue);
        assertEquals(List.of("Look away"), output);
        assertEquals(List.of(Map.of("distance", 4.5, "cues", 1L)), warnings);
        assertEquals(1L, values.get(RiftShy.CUES).orElseThrow());
        assertEquals(4.5, values.get(RiftShy.DISTANCE).orElseThrow());
        assertTrue(values.get(RiftShy.FACING).orElseThrow());
        outline(0x80F25155);
        SafeMarks.check(game, 0xF25155, Tone.DANGER, "Sees you");
        look = new Look(180, 0);
        read(cue);
        outline(0x70FFC65A);
        SafeMarks.check(game, 0xFFC65A, Tone.WARNING);
        assertFalse(values.get(RiftShy.FACING).orElseThrow());
        now += 1600;
        settings.set(RiftShy.SOUND, true);
        look = new Look(0, 0);
        read(cue);
        read(cue);
        assertEquals(2, warnings.size());
        assertEquals(Alerts.Sound.WARNING, output.getLast());
        read();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(RiftShy.DISTANCE).isEmpty());
    }

    @Test
    void standAloneAndImmediateSettings() {
        look = new Look(180, 0);
        read(tag(2, "Eek!", 4));
        Mobs mobs = game.kernel().services().get(Mobs.class);
        assertEquals("Eek!", mobs.nameTags().getFirst().text());
        assertTrue(mobs.nearby().isEmpty());
        assertTrue(output.isEmpty());
        outline(0x70FFC65A);
        settings.set(RiftShy.FACING_ONLY, false);
        assertEquals(List.of("Look away"), output);
        outline(0x80F25155);
        settings.set(RiftShy.OUTLINE, false);
        assertTrue(shapes().isEmpty());
        settings.set(RiftShy.OUTLINE, true);
        outline(0x80F25155);
        settings.set(RiftShy.RANGE, 3L);
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(RiftShy.CUES).orElseThrow());
    }

    @Test
    void groupedSpeechAndItsRawStandCountOnce() {
        look = new Look(50, 0);
        read(cue, tag(2, "[Lv5] Shy", 4),
                new SeenEntity(3, SeenEntity.MOB, "", 0, 64, 4, .6, 2));
        assertEquals(1L, values.get(RiftShy.CUES).orElseThrow());
        outline(0x70FFC65A);
        assertEquals(64, ((Shape.Outline) shapes().getFirst()).box().min().y());
        settings.set(RiftShy.FACING_DEGREES, 60L);
        outline(0x80F25155);
        assertEquals(List.of("Look away"), output);
    }

    @Test
    void onlyFourNearestAndNoViewFallback() {
        look = null;
        read(tag(8, "Eek!", 8));
        assertTrue(output.isEmpty());
        read(tag(6, "Eek!", 6), tag(5, "Eek!", 5), cue, tag(3, "Eek!", 3), tag(2, "Eek!", 2));
        assertEquals(4, shapes().size());
        assertEquals(5L, values.get(RiftShy.CUES).orElseThrow());
        assertEquals(5, ((Shape.Outline) shapes().getLast()).box().center().z());
        assertEquals(List.of("Look away"), output);
    }

    @Test
    void measuredDropDodgeAndProfileReset() {
        read(cue);
        change(10);
        now += 1600;
        read();
        now += 400;
        change(-10);
        assertEquals(10L, values.get(RiftShy.LOST).orElseThrow());
        assertEquals(1L, values.get(RiftShy.STOLEN).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 10L)), steals);
        read(cue);
        now += 3100;
        read();
        assertEquals(1L, values.get(RiftShy.DODGED).orElseThrow());
        assertEquals(List.of(Map.of()), dodges);
        profile(2);
        for (var key : List.of(RiftShy.LOST, RiftShy.STOLEN, RiftShy.DODGED))
            assertEquals(0L, values.get(key).orElseThrow());
    }

    @Test
    void serverResetKeepsTotalsAndDiscardsOpenEpisodes() {
        server("mini1A");
        read(cue);
        change(-5);
        server("mini2B");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(RiftShy.CUES).isEmpty());
        change(-10);
        assertEquals(5L, values.get(RiftShy.LOST).orElseThrow());
        look = new Look(180, 0);
        read(cue);
        assertEquals(1, warnings.size());
        outline(0x70FFC65A);
    }

    @Test
    void trackingAndTitleCanBeDisabled() {
        settings.set(RiftShy.TRACK_LOSS, false);
        settings.set(RiftShy.TITLE, false);
        read(cue);
        change(-10);
        now += 3500;
        read();
        assertTrue(output.isEmpty());
        assertTrue(warnings.isEmpty());
        assertTrue(steals.isEmpty());
        assertTrue(dodges.isEmpty());
    }

    private void cleared() {
        assertTrue(shapes().isEmpty());
        for (var key : List.of(RiftShy.CUES, RiftShy.DISTANCE, RiftShy.FACING,
                RiftShy.STOLEN, RiftShy.LOST, RiftShy.DODGED)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void scopeAndSwitch() {
        read(tag(9, "[Lv5] Shy", 4));
        assertTrue(shapes().isEmpty());
        assertTrue(output.isEmpty());
        read(cue);
        change(-5);
        island("hub");
        read(cue);
        cleared();
        assertEquals(1, warnings.size());
        island("the_rift");
        read(cue);
        assertEquals(5L, values.get(RiftShy.LOST).orElseThrow());
        outline(0x80F25155);
        settings.set(Setting.toggle("world.rift_shy.enabled", true), false);
        game.kernel().features().refresh();
        read(cue);
        cleared();
    }
}
