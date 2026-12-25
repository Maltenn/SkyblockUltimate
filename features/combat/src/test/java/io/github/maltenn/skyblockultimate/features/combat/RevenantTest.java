package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RevenantTest {
    @TempDir Path folder;
    private long now;
    private ReplayHarness game;
    private Values values;
    private int id = 1;
    private double x = 5.1;
    private String owner = "Me";
    private final List<Map<String, Object>> starts = new ArrayList<>(), ends = new ArrayList<>();

    private void setup(boolean only) {
        var module = new GeneratedModule().modules().getFirst();
        if (only) module = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("combat.revenant"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), module);
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("slayer.revenant_boom"), starts::add);
        game.services().triggers().listen(Id.of("slayer.revenant_boom_end"), ends::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        quest("Atoned Horror V");
    }

    private void quest(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Slayer Quest"), GameText.of(name))));
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void read(boolean boom) {
        read(true, boom ? 67 : 0);
    }

    private void read(boolean health, double height) {
        var entities = new ArrayList<SeenEntity>();
        entities.add(new SeenEntity(id, SeenEntity.MOB, null, x, 64, 0, .6, 1.95));
        if (health) entities.add(new SeenEntity(2, SeenEntity.NAME_TAG, "☠ Atoned Horror 4.1M/10M❤",
                x, 67.4, 0, .5, 2));
        entities.add(new SeenEntity(3, SeenEntity.NAME_TAG, "Spawned by: " + owner, x, 66.8, 0, .5, 2));
        if (height > 0) entities.add(new SeenEntity(4, SeenEntity.NAME_TAG, "Boom!", x, height, 0, .5, 2));
        game.accept(new Facts.Entities("Me", 0, 80, 0, entities));
    }

    private List<Shape.Line> ring() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Line.class::isInstance)
                .map(Shape.Line.class::cast).toList();
    }

    private List<Shape.Label> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(l -> l.text().startsWith("Boom ")).toList();
    }

    @Test
    void replacedHealthTagCountdownAndSafety() {
        setup(false);
        read(false);
        now = 30000;
        read(false, 67.4);
        assertEquals("charging", values.get(Revenant.STATE).orElseThrow());
        assertEquals(Map.of("index", 1L, "seconds", 5.0, "distance", 5.1, "inside", true), starts.getFirst());
        assertTrue(game.alerts().containsAll(List.of("title Boom!", "sound WARNING")));
        assertEquals(32, ring().size());
        assertTrue(ring().stream().noneMatch(Shape.Line::throughWalls));
        assertEquals(64.1, ring().getFirst().from().y());
        assertFalse(labels().getFirst().throughWalls());
        now += 800;
        game.ticks(2);
        assertEquals(4.2, values.get(Revenant.SECONDS).orElseThrow());
        assertEquals("Boom in ~4.2s", labels().getFirst().text());
        assertTrue(SlayerTracker.content(values).toString().contains("in ~4.2s · 5.1 m · step back"));
        x = 8;
        read(true);
        assertFalse(values.get(Revenant.INSIDE).orElseThrow());
        assertTrue(SlayerTracker.content(values).toString().contains("8.0 m · safe"));
        assertEquals(0xFF7DCFFF, ring().getFirst().argb());
        SafeMarks.check(game, 0x7DCFFF, Tone.SUCCESS);
        game.kernel().settings().set(Revenant.RADIUS, 8L);
        assertTrue(values.get(Revenant.INSIDE).orElseThrow());
        assertEquals(0xFFFF5555, ring().getFirst().argb());
        SafeMarks.check(game, 0xFF5555, Tone.DANGER, "Too close");
        now = 33000;
        game.ticks(2);
        assertEquals("Back off", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        now = 36000;
        read(true);
        game.ticks(2);
        assertEquals("Boom now", labels().getFirst().text());
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
        assertEquals(1, starts.size());
        read(false);
        now += 200;
        read(false);
        assertEquals(Map.of("lasted", 6.0, "measured", true, "inside", true), ends.getFirst());
        assertTrue(labels().isEmpty() && ring().isEmpty());
        assertFalse(SlayerTracker.content(values).toString().contains("Boom"));
    }

    @Test
    void looseTagAndDeath() {
        setup(false);
        owner = "Other";
        read(true);
        assertTrue(starts.isEmpty());
        owner = "Me";
        read(false);
        read(true, 68);
        assertEquals(1, starts.size());
        now += 4000;
        game.kernel().events().post(new MobDied(id, "Atoned Horror", OptionalLong.empty(), List.of(), true));
        assertEquals(false, ends.getFirst().get("measured"));
        assertTrue(game.kernel().services().get(Trackers.class).tracker(Id.of("revenant")).label("boom").isEmpty());
        assertTrue(values.get(Revenant.STATE).isEmpty());
        assertTrue(ring().isEmpty());
    }

    @Test
    void demandAndDisable() {
        setup(true);
        var quest = values.publish(SlayerTracker.BOSS);
        quest.set("Revenant Horror IV");
        assertFalse(game.session().mobs().wanted());
        read(true);
        assertTrue(starts.isEmpty());
        quest.set("Revenant Horror V");
        assertTrue(game.session().mobs().wanted());
        quest.clear();
        assertFalse(game.session().mobs().wanted());
        quest.set("Revenant Horror V");
        read(true);
        assertEquals(32, ring().size());
        game.kernel().settings().set(Setting.toggle("combat.revenant.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        assertFalse(game.session().mobs().wanted());
        assertTrue(ring().isEmpty() && labels().isEmpty());
        assertTrue(values.get(Revenant.STATE).isEmpty());
        assertTrue(values.get(Revenant.SECONDS).isEmpty());
    }

    private void profile(String name, String digit) {
        for (String line : List.of("You are playing on profile: " + name,
                "Profile ID: 11111111-1111-1111-1111-111111111111".replace("1", digit))) {
            game.accept(new Facts.Chat(GameText.of(line), false, List.of()));
        }
        quest("Revenant Horror V");
        read(false);
    }

    private void charge(int millis) {
        now += 1000;
        read(true);
        now += millis;
        read(false);
        now += 200;
        read(false);
    }

    @Test
    void learnsOnlyCompleteChargesOnThisProfile() {
        setup(false);
        profile("Apple", "1");
        charge(200);
        assertEquals(.2, values.get(Revenant.LAST).orElseThrow());
        charge(3000);
        assertFalse(values.get(Revenant.LEARNED).orElseThrow());
        charge(5000);
        assertEquals(4.2, values.get(Revenant.GAP).orElseThrow());
        assertTrue(values.get(Revenant.LEARNED).orElseThrow());
        assertEquals(3, values.get(Revenant.BOOMS).orElseThrow());
        profile("Banana", "2");
        assertFalse(values.get(Revenant.LEARNED).orElseThrow());
        read(true);
        now += 3000;
        profile("Apple", "1");
        assertEquals(false, ends.getLast().get("measured"));
        read(true);
        assertEquals("Boom in 4.0s", labels().getFirst().text());
        game.kernel().settings().set(Revenant.LEARN, false);
        assertEquals("Boom in ~5.0s", labels().getFirst().text());
    }

    @Test
    void serverAndIslandInterruptWithoutLearning() {
        setup(false);
        for (String island : List.of("hub", "spider_den")) {
            quest("Revenant Horror V");
            read(false);
            now += 200;
            read(true);
            now += 3000;
            game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, island, null));
            assertTrue(values.get(Revenant.STATE).isEmpty());
            assertEquals(false, ends.getLast().get("measured"));
        }
        assertEquals(2, ends.size());
    }

    @Test
    void reconfigureDuringChargeWithoutAdvancingTagMisses() {
        setup(false);
        var settings = game.kernel().settings();
        settings.set(Revenant.TITLE, false);
        settings.set(Revenant.SOUND, false);
        settings.set(Revenant.BACK_OFF, false);
        read(true);
        now += 1000;
        read(false);
        settings.set(Revenant.BOOM_TENTHS, 25L);
        assertEquals("Boom in ~1.5s", labels().getFirst().text());
        settings.set(Revenant.COLOR_DANGER, "FF112233");
        assertEquals(0xFF112233, ring().getFirst().argb());
        settings.set(Revenant.RING, false);
        settings.set(Revenant.LABEL, false);
        assertTrue(ring().isEmpty() && labels().isEmpty());
        assertTrue(ends.isEmpty());
        assertFalse(game.alerts().contains("title Boom!"));
        assertFalse(game.alerts().contains("sound WARNING"));
        assertFalse(game.alerts().contains("sound PING"));
    }

    @Test
    void replacementAndTimeoutResetTheFight() {
        setup(false);
        read(false);
        charge(3000);
        read(true);
        id = 9;
        read(true);
        assertEquals(1L, values.get(Revenant.BOOMS).orElseThrow());
        assertEquals(false, ends.getLast().get("measured"));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(ring().isEmpty());
        now += 2000;
        game.ticks(2);
        assertTrue(values.get(Revenant.BOOMS).isEmpty());
        assertEquals(false, ends.getLast().get("measured"));
    }
}
