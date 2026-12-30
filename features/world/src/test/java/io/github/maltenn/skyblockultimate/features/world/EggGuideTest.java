package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class EggGuideTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final String SPAWN = HoppityEggPatterns.SPAWN.examples().getFirst();
    private static final String FOUND = HoppityEggPatterns.FOUND.examples().getFirst();
    private static final Vec3 LOOK = new Vec3(.6, 0, -.8);
    private long now = (EggClockTest.START + 700) * 1000L;
    private Vec3 feet = new Vec3(54.5, 68, -21.5);
    private ReplayHarness game;
    private int watched;
    /** What the player has a clear view of. */
    private boolean sight;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                feature -> feature.id().value().equals("world.hoppity_eggs"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(HoppityEggs.MARK, "name");
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> types) { return () -> {}; }
            @Override public Subscription watchSent(Set<String> types) {
                assertEquals(Set.of("minecraft:happy_villager"), types);
                watched++;
                return () -> watched--;
            }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public boolean figureInSight(Vec3 at) { return sight; }
        });
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        warp("mini1A", "hub");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server, String mode) { game.warp(server, mode, "Apple", PROFILE); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void pass(int half) {
        for (int i = 0; i < half; i++) {
            now += 500;
            game.ticks(10);
        }
    }

    private void click(String item) {
        game.kernel().events().post(new ItemUsed(SpadeCheckTest.item(item, ""), feet.add(0, 1.62, 0), LOOK, now));
    }

    private void fly(Vec3 end, int from, int to) {
        Vec3 eye = feet.add(0, 1.62, 0);
        for (int i = from; i < to; i++) {
            now += 50;
            game.kernel().events().post(EggTrailTest.sent(
                    EggTrailTest.flight(eye, LOOK, end, eye.distanceTo(end) / 1.5, i), now));
        }
    }

    private void cast(String name) {
        click("EGGLOCATOR");
        fly(EggTrailTest.middle(spot(name)), 0, 15);
    }

    private static EggSpots.Spot spot(String name) {
        return EggSpots.bundled().stream().filter(s -> s.island().equals("hub") && s.name().equals(name)).findFirst().orElseThrow();
    }

    private List<String> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(s -> ((Shape.Label) s).text()).toList();
    }

    @Test void oneMarkInsteadOfAllPlaces() {
        game.kernel().settings().set(HoppityEggs.MARKER_RANGE, 128L);
        chat(SPAWN);
        pass(2);
        assertTrue(labels().stream().anyMatch(l -> l.startsWith("Egg spot")), labels().toString());
        click("ASPECT_OF_THE_END");
        assertEquals(0, watched);
        cast("Castle");
        assertEquals(List.of("Egg · Castle"), labels());
        assertEquals(1, watched);
        assertEquals("Egg", game.services().waypoints().on("hub").getFirst().name());
        pass(3);
        assertEquals(0, watched, "listens only during the flight");
        assertEquals(List.of("Egg · Castle"), labels());
        assertTrue(lines.isEmpty());
        // Another one leads somewhere else.
        cast("Bazaar");
        assertEquals(List.of("Egg · Bazaar"), labels());
        feet = spot("Bazaar").point().add(1, 0, 0);
        chat(FOUND);
        assertTrue(labels().stream().noneMatch(l -> l.startsWith("Egg ·")), labels().toString());
        assertTrue(game.services().waypoints().on("hub").isEmpty());
    }

    @Test void aClickDuringTheFlightChangesNothing() {
        click("EGGLOCATOR");
        fly(EggTrailTest.middle(spot("Castle")), 0, 4);
        click("EGGLOCATOR");
        fly(EggTrailTest.middle(spot("Castle")), 4, 15);
        assertEquals(List.of("Egg · Castle"), labels());
    }

    @Test void anUnclearTrailSaysSoOnceAndNoTrailNothing() {
        click("EGGLOCATOR");
        pass(12);
        assertTrue(lines.isEmpty());
        assertEquals(0, watched);
        click("EGGLOCATOR");
        fly(EggTrailTest.middle(spot("Castle")), 0, 4);
        pass(12);
        assertEquals(List.of("Egglocator trail unclear: use it again"), lines);
        assertEquals(List.of(), labels());
    }

    @Test void anotherEggOnTheWayKeepsASureGuess() {
        cast("Castle");
        chat(FOUND);
        game.ticks(41);
        assertTrue(labels().contains("Egg · Castle"));
        // Lunch was found, so its next spawn replaces nothing. Dinner was still out.
        now += 2_400_000;
        cast("Castle");
        chat(SPAWN);
        assertEquals(List.of("Egg · Castle"), labels());
        chat(HoppityEggPatterns.SPAWN.examples().get(2));
        assertFalse(labels().contains("Egg · Castle"));
    }

    @Test void aClickRightAfterTheEggIsForTheNextOne() {
        cast("Castle");
        pass(3);
        feet = spot("Castle").point().add(1, 0, 0);
        click("EGGLOCATOR");
        chat(FOUND);
        assertFalse(labels().contains("Egg · Castle"));
        fly(EggTrailTest.middle(spot("Bazaar")), 0, 15);
        assertEquals(List.of("Egg · Bazaar"), labels());
    }

    @Test void lookedThereInVain() {
        cast("Bazaar");
        Vec3 there = spot("Bazaar").point();
        feet = there;
        pass(1);
        feet = there.add(30, 0, 0);
        pass(1);
        assertEquals(List.of("Egg · Bazaar"), labels(), "only flew past");
        feet = there;
        pass(4);
        assertEquals(List.of("Egg · Bazaar"), labels());
        feet = there.add(30, 0, 0);
        pass(1);
        assertEquals(List.of(), labels());
    }

    @Test void theSecondPlaceAfterFiveSecondsAtTheFirst() {
        game.kernel().settings().set(HoppityEggs.LEARNED, "hub,0,70,0,first\nhub,6,70,0,second");
        click("EGGLOCATOR");
        fly(new Vec3(3.2, 70.5, .5), 0, 15);
        assertEquals(List.of("Egg? · first", "Or here · second"), labels());
        feet = new Vec3(-2, 70, 0);
        pass(12);
        assertEquals(List.of("Egg? · second"), labels());
    }

    @Test void endsWithAWarpTheHuntTheSettingAndTime() {
        cast("Castle");
        warp("mini2A", "hub");
        assertEquals(List.of(), labels());
        cast("Castle");
        chat(HoppityEggPatterns.NONE.examples().getFirst());
        assertEquals(List.of(), labels());
        cast("Castle");
        game.kernel().settings().set(HoppityEggs.LOCATOR, false);
        assertEquals(List.of(), labels());
        cast("Castle");
        assertEquals(List.of(), labels());
        game.kernel().settings().set(HoppityEggs.LOCATOR, true);
        cast("Castle");
        now += 600_000;
        pass(1);
        assertEquals(List.of(), labels());
        warp("mini3A", "garden");
        cast("Castle");
        assertEquals(List.of(), labels());
        warp("mini4A", "hub");
        chat(HoppityEggPatterns.OFF.examples().getFirst());
        cast("Castle");
        assertEquals(List.of(), labels());
        assertEquals(0, watched);
    }

    @Test void aCastBeforeTheProfileIdKeepsItsMark() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        cast("Castle");
        assertEquals(List.of("Egg · Castle"), labels());
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + PROFILE);
        assertEquals(List.of("Egg · Castle"), labels());
        // Another profile has its own eggs.
        chat("You are playing on profile: Banana");
        assertEquals(List.of(), labels());
    }

    /** Reads of what is around, five a second. */
    private void look(int times, Facts.SeenEntity... heads) {
        for (int i = 0; i < times; i++) {
            now += 200;
            game.accept(new Facts.Entities("Self", feet.x(), feet.y(), feet.z(), List.of(heads)));
            game.ticks(4);
        }
    }

    /** The stand of an egg at this place. Skins by hour: 0 is 07:00, 1 is 14:00, 2 is 21:00. */
    private Facts.SeenEntity egg(String name, int skin) {
        Vec3 at = spot(name).point().add(.5, -1.45, .5);
        return new Facts.SeenEntity(7, "head", "texture:" + game.kernel().settings().get(HoppityEggs.TEXTURES).split(",")[skin],
                at.x(), at.y(), at.z(), .5, 1);
    }

    private boolean spotMarked(String name) { return labels().contains("Egg spot · " + name); }

    @Test void aPlaceSeenWithoutAnEggIsClearedUntilTheNextEgg() {
        chat(SPAWN);
        feet = spot("Castle").point().add(12, 0, 0);
        pass(2);
        assertTrue(spotMarked("Castle"), labels().toString());
        look(10);
        assertTrue(spotMarked("Castle"), "behind a wall nothing is known");
        sight = true;
        look(EggLooks.LOOKS - 1);
        assertTrue(spotMarked("Castle"));
        look(1);
        assertFalse(spotMarked("Castle"), labels().toString());
        // Not seen again by walking around.
        feet = feet.add(10, 0, 0);
        pass(4);
        assertFalse(spotMarked("Castle"));
        chat(HoppityEggPatterns.SPAWN.examples().get(2));
        assertTrue(spotMarked("Castle"), "the new egg can be anywhere");
    }

    @Test void aPlaceWithAnEggStaysAndComesBackWhenSeen() {
        chat(SPAWN);
        feet = spot("Castle").point().add(12, 0, 0);
        pass(2);
        sight = true;
        look(10, egg("Castle", 1));
        assertTrue(spotMarked("Castle"));
        look(EggLooks.LOOKS);
        assertFalse(spotMarked("Castle"));
        sight = false;
        look(1, egg("Castle", 1));
        assertFalse(spotMarked("Castle"), "an egg behind a wall is not given away");
        sight = true;
        look(1, egg("Castle", 1));
        assertTrue(spotMarked("Castle"));
    }

    @Test void anEggTheProfileHadIsNoEgg() {
        chat(SPAWN);
        chat(HoppityEggPatterns.SPAWN.examples().get(1));
        chat(HoppityEggPatterns.SPAWN.examples().get(2));
        feet = spot("Castle").point().add(1, 0, 0);
        pass(2);
        chat(FOUND);
        look(1, egg("Castle", 1));
        assertFalse(spotMarked("Castle"), "taken: gone at once, also without a look");
        chat(HoppityEggPatterns.SPAWN.examples().get(4));
        pass(2);
        assertFalse(spotMarked("Castle"), "the egg that was taken still stands there");
    }

    @Test void noLineToAPlaceWithoutAnEgg() {
        cast("Castle");
        pass(3);
        feet = spot("Castle").point().add(20, 0, 0);
        pass(2);
        assertEquals(List.of("Egg · Castle"), labels());
        sight = true;
        look(EggLooks.LOOKS);
        assertEquals(List.of(), labels());
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        // Pointing there again leads nowhere either, and says why.
        click("EGGLOCATOR");
        fly(EggTrailTest.middle(spot("Castle")), 0, 15);
        assertEquals(List.of(), labels());
        pass(4);
        assertEquals(List.of("Egglocator points where you saw no egg"), lines);
        cast("Bazaar");
        assertEquals(List.of("Egg · Bazaar"), labels());
    }

    @Test void aSharedEggThatIsNotThereGoes() {
        String share = HoppityEggPatterns.BLOCKER.examples().getFirst();
        chat(share);
        feet = new Vec3(20, 70, -40);
        pass(2);
        assertEquals(1, game.services().waypoints().on("hub").size());
        sight = true;
        look(EggLooks.LOOKS);
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        chat(share);
        assertTrue(game.services().waypoints().on("hub").isEmpty(), "known to be empty");
    }

    @Test void aWarpForgetsWhatWasSeen() {
        chat(SPAWN);
        feet = spot("Castle").point().add(12, 0, 0);
        pass(2);
        sight = true;
        look(EggLooks.LOOKS);
        assertFalse(spotMarked("Castle"));
        sight = false;
        warp("mini2A", "hub");
        pass(2);
        assertTrue(spotMarked("Castle"), labels().toString());
    }
}
