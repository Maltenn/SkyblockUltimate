package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;

class InvisibugsTest {
    private ReplayHarness game;
    private long now;
    private int watches;
    private boolean available = true;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.invisibug"))).toList())).toList();
        var feature = modules.getFirst().features().getFirst();
        assertEquals(RulesRating.GREY, feature.rating());
        assertFalse(feature.enabledByDefault());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        game.services().setParticles(new Particles() {
            @Override public boolean available() { return available; }
            @Override public Subscription watch(Set<String> types) {
                assertEquals(Set.of("minecraft:crit"), types);
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "foraging_2", null));
        assertEquals(0, watches);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void toggle(boolean enabled) {
        game.kernel().settings().set(Setting.toggle("foraging.invisibug.enabled", false), enabled);
        game.kernel().features().refresh();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
    }

    private void spark(double x) {
        now += 100;
        game.kernel().events().post(new ParticleSeen("minecraft:crit", new Vec3(x, 64, 0), now));
    }

    @Test void confirmedTrailAndExpiry() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.invisibug_seen"), events::add);
        toggle(true);
        assertEquals(1, watches);
        spark(8);
        spark(8.5);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        spark(9);
        assertEquals(1, game.services().worldShapes().shapes().stream()
                .filter(s -> s instanceof Shape.Outline o && !o.throughWalls() && o.filled()).count());
        assertEquals(1L, values.get(Invisibugs.NEARBY).orElseThrow());
        assertEquals(9.0, values.get(Invisibugs.DISTANCE).orElseThrow());
        assertEquals(1, events.size());
        now += 1500;
        game.ticks(2);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(Invisibugs.NEARBY).isEmpty());
        toggle(false);
        assertEquals(0, watches);
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
    }

    @Test void ignoreExplainedParticlesAndReleaseOnLeaving() {
        toggle(true);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.MOB, null, 6, 64, 0, 1, 2),
                new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv5] Zombie 10/10❤", 6, 66, 0, 1, 1),
                new SeenEntity(3, SeenEntity.BODY, "minecraft:frog", 10, 64, 0, 1, 1))));
        assertFalse(game.session().mobs().nearby().isEmpty());
        for (int i = 0; i < 4; i++) {
            spark(7);
            spark(10);
        }
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertEquals(0, watches);
    }

    @Test void unavailableDoesNothing() {
        available = false;
        toggle(true);
        assertEquals(0, watches);
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(Invisibugs.NEARBY).isEmpty());
        assertTrue(values.get(Invisibugs.DISTANCE).isEmpty());
    }
}
