package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class EggGuessTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final EggSpots.Spot PLACE = EggSpots.bundled().stream().filter(s -> s.island().equals("hub")).findFirst().orElseThrow();
    private static final Vec3 EGG = PLACE.point().add(.5, .5, .5);
    @TempDir Path folder;
    private long now = (EggClockTest.START + 700) * 1000;
    private ReplayHarness game;
    private Vec3 feet = EGG.add(90, 0, 40);
    private int watching;
    private final List<Map<String, Object>> guesses = new ArrayList<>();

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                feature -> feature.id().value().equals("world.hoppity_eggs"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().get(Triggers.class).listen(Id.of("world.hoppity_egg_guessed"), guesses::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            @Override public Subscription watch(Set<String> types) { return () -> { }; }
            @Override public boolean available() { return true; }
            @Override public boolean sentAvailable() { return true; }
            @Override public Subscription watchSent(Set<String> types) {
                assertEquals(Set.of(EggTrail.SPARK), types);
                watching++;
                return () -> watching--;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    private static final Vec3 LOOK = new Vec3(0, 0, -1);

    private void use() { game.kernel().events().post(new ItemUsed(SpadeCheckTest.item("EGGLOCATOR", ""), eye(), LOOK, now)); }
    private Vec3 eye() { return feet.add(0, 1.62, 0); }

    private void spark(Vec3 at) {
        now += 50;
        game.kernel().events().post(new ParticleSent(EggTrail.SPARK, at, new Vec3(0, 0, 0), 1, 0, false, now));
    }

    private void fly(Vec3 end, int count) {
        var start = eye().add(0, 0, -1);
        SpadeCurveTest.sample(new SpadeCurve(start, LOOK), end, count).forEach(this::spark);
    }

    private List<String> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(Shape.Label::throughWalls).map(Shape.Label::text).toList();
    }

    @Test void sparksLeadToTheKnownPlaceAndTheFindEndsIt() {
        fly(EGG, 12);
        assertEquals(List.of(), labels());
        use();
        assertEquals(1, watching);
        spark(eye().add(20, 0, 0));
        fly(EGG.add(1, 1, 0), 14);
        assertEquals(List.of("Egg · " + PLACE.name()), labels());
        assertEquals(1, guesses.size());
        assertEquals(PLACE.name(), guesses.getFirst().get("place"));
        now += 5000;
        game.ticks(20);
        assertEquals(0, watching);
        assertEquals(List.of(), game.said());
        chat(HoppityEggPatterns.FOUND.examples().getFirst());
        assertEquals(List.of(), labels());
        assertTrue(values().get(EggGuess.DISTANCE).isEmpty());
    }

    @Test void anUnknownPlaceIsAnAreaAndLeavingItEmptyEndsIt() {
        use();
        Vec3 nowhere = EGG.add(60, 40, -70);
        fly(nowhere, 16);
        assertEquals(List.of("Egg near here"), labels());
        feet = nowhere;
        game.ticks(20);
        assertEquals(List.of("Egg near here"), labels());
        feet = nowhere.add(20, 0, 0);
        game.ticks(20);
        assertEquals(List.of(), labels());
    }

    @Test void aBrokenTrailSaysSoAndAWarpForgets() {
        use();
        for (int i = 0; i < 6; i++) spark(eye().add(0, i % 2 * .5 + i * .02, -1 - i * 2.9));
        now += 5000;
        game.ticks(20);
        if (labels().isEmpty()) assertEquals("No egg place read · use the Egglocator again", values().get(LINE).orElse(""));
        use();
        fly(EGG, 14);
        game.warp("mini2A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(List.of(), labels());
        assertEquals(0, watching);
    }

    @Test void offInSettings() {
        game.kernel().settings().set(HoppityEggs.LOCATOR, false);
        use();
        assertEquals(0, watching);
    }

    private Values values() { return game.kernel().services().get(Values.class); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
}
