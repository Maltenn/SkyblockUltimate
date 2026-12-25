package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SecretTrackerTest {
    private static final Vec3 EYE = new Vec3(-150, 71.6, -150);
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = EYE.add(0, -1.6, 0);
    private long now = 1_000_000;
    private int watches;

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(), Set.of(),
                module.features().stream().filter(f -> f.id().equals(Id.of("dungeons.secret_tracker"))).toList()));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public boolean sentAvailable() { return true; }
            public Subscription watch(Set<String> types) { return () -> {}; }
            public Subscription watchSent(Set<String> types) {
                assertEquals(Set.of(SecretTracker.PARTICLE), types);
                watches++;
                return () -> watches--;
            }
        });
        game.warp("mini1A", "dungeon", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void use() {
        game.kernel().events().post(new ItemUsed(new SkyblockItem(SecretTracker.ITEM, Optional.empty(), "Secret Tracker", List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()),
                EYE, new Vec3(1, 0, 0), now));
    }

    /** Half a block apart, as the item sends them, towards this place. */
    private void trail(Vec3 to, int count) {
        double length = to.distanceTo(EYE);
        for (int i = 0; i < count; i++) {
            double t = i * .5 / length;
            spark(EYE.add((to.x() - EYE.x()) * t, (to.y() - EYE.y()) * t, (to.z() - EYE.z()) * t), 1);
            now += 20;
        }
    }

    private void spark(Vec3 at, int count) {
        game.kernel().events().post(new ParticleSent(SecretTracker.PARTICLE, at, new Vec3(0, 0, 0), count, 0f, true, now));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private Vec3 label() { return ((Shape.Label) shapes().getLast()).position().add(0, -1.1, 0); }

    @Test void trailAndLineTogetherGiveThePlace() {
        Vec3 secret = EYE.add(30, 15, 23.33);
        use();
        assertEquals(1, watches);
        trail(secret, 8);
        spark(EYE.add(1, 5, 1), 1);
        spark(EYE.add(4, 1, 3), 6);
        assertTrue(shapes().isEmpty(), "no distance yet");
        game.accept(DungeonsTest.chat("There's a secret 38 blocks in front of you and 15 blocks above you!"));
        assertEquals(2, shapes().size());
        assertTrue(label().distanceTo(secret) < 1.5, label().toString());
        assertEquals(41, values.get(SecretTracker.DISTANCE).orElseThrow(), 2);
        feet = secret.add(1, -1, 0);
        game.ticks(4);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(SecretTracker.DISTANCE).isEmpty());
        assertEquals(0, watches);
    }

    @Test void aKnownSecretNearbyIsTheOneMeant() {
        try (var known = values.publish(RoomMarks.PLACES)) {
            known.set(new RoomMarks.Places("Andesite", Map.of(new Vec3(-140, 71, -151), "Chest", new Vec3(-120, 71, -150), "Lever")));
            use();
            game.accept(DungeonsTest.chat("There's a secret 11 blocks in front of you!"));
            trail(EYE.add(11, 0, 0), 6);
            assertEquals("Chest", ((Shape.Label) shapes().getLast()).text());
            assertEquals(new Vec3(-139.5, 71.5, -150.5).x(), label().x(), .001);
            known.set(new RoomMarks.Places("Altar", Map.of()));
            game.ticks(4);
            assertEquals(2, shapes().size(), "another room says nothing about it");
            known.set(new RoomMarks.Places("Andesite", Map.of(new Vec3(-120, 71, -150), "Lever")));
            game.ticks(4);
            assertTrue(shapes().isEmpty(), "taken");
        }
    }

    @Test void noneLeftAndOldAnswersShowNothing() {
        game.accept(DungeonsTest.chat("There's a secret 11 blocks in front of you!"));
        assertTrue(shapes().isEmpty());
        use();
        trail(EYE.add(11, 0, 0), 6);
        game.accept(DungeonsTest.chat("There are no missing secrets near you!"));
        assertTrue(shapes().isEmpty());
        assertEquals(0, watches);
        use();
        trail(EYE.add(0, 0, 11), 6);
        use();
        game.accept(DungeonsTest.chat("There's a secret 11 blocks in front of you!"));
        assertTrue(label().distanceTo(EYE.add(0, 0, 11)) < .5, "a click during the trail does not start over");
        now += 130_000;
        game.ticks(4);
        assertTrue(shapes().isEmpty());
        assertEquals(0, watches);
    }
}
