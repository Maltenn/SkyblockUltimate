package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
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

class VoidLaserTest {
    private long now;
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        for (String event : List.of("start", "soon", "end")) {
            game.services().triggers().listen(Id.of("slayer.void_laser_" + event), data -> {
                events.add(event);
                fields.add(data);
            });
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_3");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of("Voidgloom Seraph IV"))));
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void read(String owner, String hp, SeenEntity... extras) {
        var entities = new ArrayList<>(List.of(extras));
        entities.add(new SeenEntity(1, SeenEntity.MOB, null, 3, 64, 0, .6, 2.9));
        entities.add(new SeenEntity(2, SeenEntity.NAME_TAG, "☠ Voidgloom Seraph " + hp + "❤", 3, 67.4, 0, .5, 2));
        entities.add(new SeenEntity(3, SeenEntity.NAME_TAG, "Spawned by: " + owner, 3, 66.8, 0, .5, 2));
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private SeenEntity seat(int id) {
        return new SeenEntity(id, SeenEntity.RIDE, "minecraft:armor_stand", 3, 63, 0, .5, 2, "rider:1", 0L);
    }

    private List<Shape.Label> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(label -> label.text().startsWith("Laser ")).toList();
    }

    private void dismount(long firstMiss) {
        now = firstMiss;
        read("Me", "175M");
        assertEquals("laser", values.get(VoidLaser.STATE).orElseThrow());
        now += 200;
        read("Me", "175M");
    }

    @Test
    void realWiringCountsDownBetweenReadsAndLearnsFromConfirmedDismounts() {
        read("Me", "175M", seat(10));
        assertEquals("laser", values.get(VoidLaser.STATE).orElseThrow());
        assertEquals("laser", values.get(VoidLaser.FIGHT_PHASE).orElseThrow());
        assertEquals(8, values.get(VoidLaser.LENGTH).orElseThrow());
        assertEquals(8, values.get(VoidLaser.SECONDS).orElseThrow());
        assertEquals("ride", fields.getFirst().get("source"));
        assertEquals(1, labels().size());
        assertFalse(labels().getFirst().throughWalls());
        assertFalse(labels().getFirst().showDistance());
        now = 1600;
        game.ticks(2);
        assertEquals(6.4, values.get(VoidLaser.SECONDS).orElseThrow());
        assertEquals("Laser 6.4s", labels().getFirst().text());
        assertTrue(SlayerTracker.content(values).toString().contains("Laser"));
        assertEquals(List.of("start"), events);
        dismount(7000);
        assertEquals(List.of("start", "end"), events);
        assertEquals(true, fields.getLast().get("measured"));
        assertEquals(7.0, fields.getLast().get("lasted"));
        assertEquals(1L, values.get(VoidLaser.SESSION).orElseThrow());
        assertEquals(7, values.get(VoidLaser.LAST_SECONDS).orElseThrow());
        assertTrue(labels().isEmpty());
        assertFalse(SlayerTracker.content(values).toString().contains("Laser"));
        now = 10000;
        read("Me", "175M", seat(11));
        dismount(17000);
        assertTrue(values.get(VoidLaser.LEARNED).orElseThrow());
        assertEquals(7, values.get(VoidLaser.LENGTH).orElseThrow());
        location("hub");
        location("combat_3");
        read("Me", "175M", seat(12));
        assertEquals(7, values.get(VoidLaser.SECONDS).orElseThrow());
        game.kernel().settings().set(VoidLaser.LEARN, false);
        assertEquals(8, values.get(VoidLaser.SECONDS).orElseThrow());
    }

    @Test
    void leavingMidLaserIsNotItsEnd() {
        read("Me", "175M", seat(10));
        assertEquals(List.of("start"), events);
        game.accept(new Facts.Connection(true));
        assertEquals(List.of("start"), events);
        assertTrue(game.alerts().stream().noneMatch(a -> a.contains("over")));
        location("combat_3");
        assertEquals(0L, values.get(VoidLaser.SESSION).orElseThrow());
    }

    @Test
    void tierFourWarningAndEstimatedPhase() {
        game.session().mobs().ridingAvailable(false);
        read("Me", "109M/210M");
        assertEquals("soon", values.get(VoidLaser.STATE).orElseThrow());
        assertEquals(4_000_000L, fields.getFirst().get("health_left"));
        assertTrue(SlayerTracker.content(values).toString().contains("Laser in"));
        read("Me", "105M/210M");
        now = 1000;
        read("Me", "105M/210M");
        assertEquals(List.of("soon", "start"), events);
        assertEquals("health", values.get(VoidLaser.SOURCE).orElseThrow());
        assertEquals("Laser ~7.0s · 2 of 3", labels().getFirst().text());
        assertTrue(SlayerTracker.content(values).toString().contains("~7.0s · 2 of 3"));
        read("Me", "100M/210M");
        assertEquals(false, fields.getLast().get("measured"));
        assertTrue(values.get(VoidLaser.LAST_SECONDS).isEmpty());
    }

    @Test
    void ownershipShieldAndScope() {
        read("Other", "175M", seat(10));
        assertTrue(values.get(VoidLaser.FIGHT_PHASE).isEmpty());
        assertTrue(events.isEmpty());
        read("Me", "175M", new SeenEntity(4, SeenEntity.NAME_TAG, "12 Hits", 3, 67, 0, .5, 2));
        assertEquals("shield", values.get(VoidLaser.FIGHT_PHASE).orElseThrow());
        location("hub");
        read("Me", "175M", seat(10));
        assertTrue(values.get(VoidLaser.STATE).isEmpty());
        assertTrue(events.isEmpty());
        location("combat_3");
        read("Me", "175M", seat(10));
        assertEquals(1, labels().size());
        game.kernel().settings().set(Setting.toggle("combat.void_laser.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        assertTrue(labels().isEmpty());
        assertTrue(values.get(VoidLaser.STATE).isEmpty());
        assertTrue(values.get(VoidLaser.SECONDS).isEmpty());
        assertTrue(values.get(VoidLaser.SESSION).isEmpty());
    }

    @Test
    void settingsRefreshWithoutAnExtraMissingSeatRead() {
        read("Me", "183M/210M");
        assertTrue(events.isEmpty());
        game.kernel().settings().set(VoidLaser.SOON_PERCENT, 4L);
        assertEquals(List.of("soon"), events);
        game.kernel().settings().set(VoidLaser.LASER_AT, "1/2");
        assertTrue(values.get(VoidLaser.STATE).isEmpty());
        assertEquals(78_000_000L, values.get(VoidLaser.NEXT_HEALTH).orElseThrow());
        read("Me", "105M/210M", seat(10));
        now = 5000;
        read("Me", "105M/210M");
        game.kernel().settings().set(VoidLaser.LABEL, false);
        assertTrue(labels().isEmpty());
        game.kernel().settings().set(VoidLaser.LASER_TENTHS, 90L);
        assertEquals(4, values.get(VoidLaser.SECONDS).orElseThrow());
        assertEquals(List.of("soon", "start"), events);
        read("Me", "105M/210M", seat(10));
        assertEquals(List.of("soon", "start"), events);
    }

    @Test
    void mutedAlertsKeepEventsAndAnExpiredGraceEndsUnmeasured() {
        for (var toggle : List.of(VoidLaser.TITLE, VoidLaser.SOUND, VoidLaser.END_ALERT, VoidLaser.SOON)) {
            game.kernel().settings().set(toggle, false);
        }
        read("Me", "180M/210M");
        read("Me", "175M/210M", seat(10));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        now = 2100;
        game.ticks(2);
        assertTrue(values.get(VoidLaser.FIGHT_PHASE).isEmpty());
        assertEquals(List.of("soon", "start", "end"), events);
        assertEquals(false, fields.getLast().get("measured"));
        assertTrue(game.alerts().stream().noneMatch(a -> a.contains("Laser") || a.startsWith("sound ")));
    }

    @Test
    void missingBossHidesLabelAndDeathEndsWithoutTraining() {
        read("Me", "175M", seat(10));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(labels().isEmpty());
        now = 1000;
        read("Me", "175M", seat(10));
        assertEquals(List.of("start"), events);
        game.accept(new Facts.Entities("Me", 0, 64, 0,
                List.of(new SeenEntity(1, SeenEntity.DEAD, null, 3, 64, 0, 0, 0))));
        assertEquals(List.of("start", "end"), events);
        assertEquals(false, fields.getLast().get("measured"));
        assertTrue(values.get(VoidLaser.FIGHT_PHASE).isEmpty());
    }
}
