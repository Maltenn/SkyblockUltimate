package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftVoltTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 1000;

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
        profile(1);
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (id == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private List<Map<String, Object>> listen(Id id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(id, events::add);
        return events;
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void read(String hash, double x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.NAME_TAG, "[Lv7] Volt 20/20❤", x, 66, 0, .5, 2),
                new SeenEntity(2, SeenEntity.HEAD, "texture:" + hash, x, 64, 0, .5, 2, 4L))));
    }

    private void strike() {
        game.kernel().events().post(new SoundHeard("minecraft:entity.lightning_bolt.impact",
                1, 1, new Vec3(4, 64, 0), false, now));
    }

    private Shape.Line firstSegment() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Line.class::isInstance)
                .map(Shape.Line.class::cast).findFirst().orElseThrow();
    }

    @Test
    void ringFollowsPositionRadiusAndDangerColor() {
        settings.set(RiftVolt.TEXTURES, "charging=a");
        read("a", 4);
        var initial = firstSegment();
        assertEquals(12, initial.from().x());
        settings.set(RiftVolt.RADIUS, 5L);
        assertEquals(9, firstSegment().from().x());
        read("a", 6);
        assertEquals(11, firstSegment().from().x());
        assertNotEquals(initial.argb(), firstSegment().argb());
        read("a", 4);
        assertEquals(initial.argb(), firstSegment().argb());
    }

    @Test
    void changingNamesRechecksBothHitsAndMisses() {
        read("a", 4);
        assertEquals(1L, values.get(RiftVolt.NEARBY).orElseThrow());
        settings.set(RiftVolt.NAMES, "Different");
        assertTrue(values.get(RiftVolt.NEARBY).isEmpty());
        read("a", 4);
        assertTrue(values.get(RiftVolt.NEARBY).isEmpty());
        settings.set(RiftVolt.NAMES, "Volt");
        read("a", 6);
        assertEquals(1L, values.get(RiftVolt.NEARBY).orElseThrow());
    }

    @Test
    void oncePerEpisodeEvenWithReentry() {
        List<Alerts.Sound> sounds = new ArrayList<>();
        game.services().setOutput(new ClientOutput() {
            @Override public void chat(String text) {
                // The settings check after each test pastes nonsense into the imports, and they answer.
                if (!text.contains("in that text")) fail(text);
            }
            @Override public void sound(Alerts.Sound sound) { sounds.add(sound); }
        });
        settings.set(RiftVolt.TEXTURES, "charging=a, friendly=b");
        var warnings = listen(RiftVolt.CHARGING);
        var changes = listen(RiftVolt.TRANSITION);
        var hits = listen(RiftVolt.STRIKE);
        var title = ValueKey.of("sbu.alert.title", String.class);
        read("a", 12);
        assertTrue(warnings.isEmpty());
        assertTrue(values.get(title).isEmpty());
        assertTrue(sounds.isEmpty());
        now += 2100;
        read("a", 4);
        assertEquals("Volt charging 9.9s", values.get(title).orElseThrow());
        assertEquals(9.9, values.get(RiftVolt.SECONDS).orElseThrow());
        read("a", 12);
        read("a", 4);
        assertEquals(1, warnings.size());
        assertEquals(false, warnings.getFirst().get("guessed"));
        assertEquals(List.of(Alerts.Sound.BELL), sounds);
        strike();
        assertEquals(1L, values.get(RiftVolt.STRIKES).orElseThrow());
        assertEquals(List.of(Map.of("distance", 4.0, "inside", true)), hits);
        read("b", 4);
        assertEquals(List.of(Map.of("from", "charging", "to", "friendly", "distance", 4.0)), changes);
        assertTrue(values.get(RiftVolt.SECONDS).isEmpty());
        read("a", 4);
        assertEquals(2, warnings.size());
        assertEquals(2, sounds.size());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        for (var key : List.of(RiftVolt.STATE, RiftVolt.DISTANCE, RiftVolt.NEARBY, RiftVolt.SECONDS,
                RiftVolt.IN_RANGE, RiftVolt.STRIKES)) assertTrue(values.get(key).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void theKnownSkinsWarnOnTheFirstCharge() {
        read("7aea6251e58e3d20552a035d424561eaee083feacd1e6cb3c2a5cf945ce6d76e", 4);
        assertEquals("friendly", values.get(RiftVolt.STATE).orElseThrow());
        read("8f9ede970d40c5b245cbd651349ee166f695d250345f8f0e63fcb10cfb5a2b78", 4);
        assertEquals("hostile", values.get(RiftVolt.STATE).orElseThrow());
        read("e1b1bfb536b6416b26a283d2d8ad4b1771bbe5b76896e2727d5e833bc894982d", 4);
        assertEquals("charging", values.get(RiftVolt.STATE).orElseThrow());
        assertEquals(12, values.get(RiftVolt.SECONDS).orElseThrow());
    }

    @Test
    void guessesAndLearningAreProfileLocal() {
        settings.set(RiftVolt.TEXTURES, "");
        var learned = listen(RiftVolt.LEARNED);
        read("a", 4);
        read("b", 4);
        assertEquals("Volt changed mood nearby", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertTrue(values.get(ValueKey.of("sbu.alert.title", String.class)).isEmpty());
        now += 2500;
        strike();
        strike();
        assertEquals(List.of(Map.of("texture", "b", "votes", 2L)), learned);
        read("b", 4);
        assertEquals("charging", values.get(RiftVolt.STATE).orElseThrow());
        profile(2);
        read("b", 4);
        assertEquals("unknown", values.get(RiftVolt.STATE).orElseThrow());
        profile(1);
        read("b", 4);
        assertEquals("charging", values.get(RiftVolt.STATE).orElseThrow());
    }

    @Test
    void depthTestedShapesAndCleanup() {
        settings.set(RiftVolt.TEXTURES, "charging=a");
        read("a", 4);
        var shapes = game.services().worldShapes().shapes();
        assertEquals(34, shapes.size());
        SafeMarks.words(game, "Charging");
        var lines = shapes.stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
        assertEquals(32, lines.size());
        assertEquals(lines.getFirst().from(), lines.getLast().to());
        for (var shape : shapes) assertTrue(switch (shape) {
            case Shape.Line line -> !line.throughWalls();
            case Shape.Outline box -> !box.throughWalls() && !box.filled();
            case Shape.Label label -> !label.throughWalls();
            default -> false;
        });
        settings.set(RiftVolt.OUTLINE, false);
        settings.set(RiftVolt.RING, false);
        settings.set(RiftVolt.COUNTDOWN, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(RiftVolt.RING, true);
        assertEquals(32, game.services().worldShapes().shapes().size());
        settings.set(Setting.toggle("world.rift_volt.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(RiftVolt.STATE).isEmpty());
        assertFalse(game.hud().widgets().contains(Id.of("world.rift_volt")));
    }
}
