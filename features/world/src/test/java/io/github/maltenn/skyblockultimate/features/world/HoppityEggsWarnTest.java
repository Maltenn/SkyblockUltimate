package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.world.HoppityEggs.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class HoppityEggsWarnTest {
    @TempDir Path folder;
    private long now = EggClockTest.START + 700;
    private ReplayHarness game;
    private Vec3 feet = new Vec3(0, 70, 0);
    private Values values;
    private final List<Map<String, Object>> warnings = new ArrayList<>();
    private final List<Map<String, Object>> learned = new ArrayList<>();
    private final List<Map<String, Object>> finds = new ArrayList<>();
    private static final String SPAWN = HoppityEggPatterns.SPAWN.examples().getFirst();
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochSecond(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(Id.of("world.hoppity_egg_wasting"), warnings::add);
        triggers.listen(Id.of("world.hoppity_spot_learned"), learned::add);
        triggers.listen(Id.of("world.hoppity_egg_found"), finds::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        profile(1);
    }

    @AfterEach void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void island(String mode) { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null)); }
    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }
    private void advance(int seconds) { now += seconds; game.ticks(20); }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test void quietAndOffSeason() {
        advance(2270);
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertTrue(values.get(DISPLAY).isEmpty());
        assertTrue(shapes().isEmpty());
        assertTrue(warnings.isEmpty());
        assertTrue(game.alerts().isEmpty());
        advance(120000);
        chat(SPAWN);
        for (var key : List.of(ACTIVE, NEXT, READY, VISITED, KNOWN, WASTE, MEAL, FOUND, DISPLAY))
            assertTrue(values.get(key).isEmpty());
    }

    @Test void onceEvenAfterWarp() {
        chat(SPAWN);
        advance(2270);
        assertEquals(1, warnings.size());
        assertEquals(130L, warnings.getFirst().get("seconds"));
        assertTrue(values.get(LINE).orElseThrow().contains("Lunch egg respawns"));
        game.ticks(81); // Alert expiry uses client ticks, independent of the calendar.
        assertTrue(values.get(LINE).isEmpty());
        int alerts = game.alerts().size();
        for (String mode : List.of("mining_3", "hub")) {
            island(mode);
            chat(SPAWN);
            advance(12);
            assertTrue(values.get(LINE).isEmpty());
        }
        assertEquals(1, warnings.size());
        assertEquals(alerts, game.alerts().size());
        advance(2400);
        chat(SPAWN);
        assertEquals(2, warnings.size());
    }

    @Test void activationGrace() {
        advance(2270);
        island("mining_3");
        chat(SPAWN);
        advance(9);
        assertTrue(warnings.isEmpty());
        advance(1);
        assertEquals(1, warnings.size());
    }

    @Test void hitman() {
        var slots = values.publish(SLOTS);
        slots.set(2L);
        chat(SPAWN);
        advance(2270);
        assertTrue(values.get(DISPLAY).orElseThrow().details().contains("Hitman catches missed eggs (2 slots)"));
        assertTrue(warnings.isEmpty());
        assertTrue(values.get(WASTE).isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        slots.set(0L);
        advance(1);
        assertEquals(1, warnings.size());
        slots.close();
    }

    @Test void serverCorrectionSurvivesWarp() {
        chat(HoppityEggPatterns.OFF.examples().getFirst());
        island("mining_3");
        chat(SPAWN);
        assertTrue(values.get(ACTIVE).isEmpty());
        chat(HoppityEggPatterns.BEGIN.examples().getFirst());
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertTrue(values.get(DISPLAY).isEmpty());
    }

    @Test void exactFindAndRepeat() {
        chat(SPAWN);
        assertTrue(values.get(DISPLAY).orElseThrow().rows().getFirst().startsWith("Lunch · ready"));
        String hash = game.kernel().settings().get(TEXTURES).split(",")[1];
        var heads = new Facts.Entities("Self", 0, 70, 0, List.of(
                new Facts.SeenEntity(7, "head", "texture:" + hash, 1.5, 70, 0, .5, 1)));
        chat(HoppityEggPatterns.FOUND.examples().getFirst());
        game.accept(heads);
        assertEquals(1L, values.get(FOUND).orElseThrow());
        assertTrue(values.get(READY).isEmpty());
        assertEquals(List.of(Map.of("island", "hub", "x", 1, "y", 72, "z", 0)), learned);
        assertEquals(true, finds.getFirst().get("new_spot"));
        chat("You have already collected this Chocolate Lunch Egg! Try again when it respawns!");
        game.accept(heads);
        assertEquals(1, learned.size());
        assertEquals(1L, values.get(VISITED).orElseThrow());
        advance(350);
        chat(HoppityEggPatterns.SPAWN.examples().get(2));
        assertEquals("Found here before", assertInstanceOf(Shape.Label.class, shapes().getFirst()).text());
        profile(2);
        assertTrue(values.get(VISITED).isEmpty());
        assertTrue(values.get(FOUND).isEmpty());
        chat(SPAWN);
        assertEquals(4, shapes().size(), "the other profile's find and the bundled place at the Bazaar");
        profile(1);
        assertEquals(1L, values.get(FOUND).orElseThrow());
        assertEquals(1L, values.get(READY).orElseThrow());
    }

    @Test void liveModesAndDepth() {
        game.kernel().settings().set(LEARNED, "galatea,3,70,0,stairs\ngarden,2,70,0,a\nprivate_island,1,70,0,b");
        for (String mode : List.of("garden", "dynamic", "foraging_2")) {
            island(mode);
            chat(SPAWN);
            if (!mode.equals("foraging_2")) assertTrue(shapes().isEmpty());
        }
        assertEquals(2, shapes().size());
        assertFalse(assertInstanceOf(Shape.Outline.class, shapes().getFirst()).throughWalls());
        chat(HoppityEggPatterns.NONE.examples().getFirst());
        assertTrue(shapes().isEmpty());
    }

    @Test void temporaryShare() {
        String message = HoppityEggPatterns.BLOCKER.examples().getFirst();
        chat(message.replace("12,", "500,"));
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        chat(message);
        assertEquals(1, game.services().waypoints().on("hub").size());
        advance(121);
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        chat(message);
        chat(HoppityEggPatterns.FOUND.examples().getFirst());
        chat(message);
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        game.ticks(41);
        assertTrue(game.kernel().settings().get(LEARNED).startsWith("hub,0,70,0,~"));
    }

    /** Shares arrive in public chat, where many players have a profile emblem before their name. */
    @Test void shareFromAPlayerWithAnEmblem() {
        chat("[264] ♫ [MVP+] Player1: [SkyHanni] Lunch Chocolate Egg located at x: 12, y: 70, z: -40 (on a lower platform)");
        assertEquals(1, game.services().waypoints().on("hub").size());
    }

    /** Warp suggestions look under the live name of the island. */
    @Test void sharedEggIsATargetOnEveryIsland() {
        island("mining_3");
        chat(HoppityEggPatterns.BLOCKER.examples().getFirst());
        assertEquals(1, game.services().waypoints().on("mining_3").size());
    }

    @Test void spotsFollowTheProfileTheImportAndNewFinds() {
        game.kernel().settings().set(LEARNED, "hub,1,70,1,Stairs\nhub,30,70,1,Roof");
        chat(SPAWN);
        assertEquals(20L, values.get(KNOWN).orElseThrow());
        assertTrue(values.get(VISITED).isEmpty());
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("world_hoppity"));
        tracker.setLabel("spots", "hub,1,70,1");
        island("mining_3");
        island("hub");
        assertEquals(1L, values.get(VISITED).orElseThrow());
        profile(2);
        assertTrue(values.get(VISITED).isEmpty());
        assertEquals(20L, values.get(KNOWN).orElseThrow());
        profile(1);
        assertEquals(1L, values.get(VISITED).orElseThrow());
        game.kernel().settings().set(LEARNED, "hub,1,70,1,Stairs");
        assertEquals(19L, values.get(KNOWN).orElseThrow());
    }

    @Test void firstVisitMarksPlacesOnlyWhileAnEggIsReady() {
        feet = new Vec3(-7, 82, 152);
        advance(1);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(DISPLAY).isEmpty());
        chat(SPAWN);
        advance(1);
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label label
                && label.text().equals("Egg spot · Big useless door") && !label.throughWalls()));
        assertTrue(values.get(VISITED).isEmpty());
        assertTrue(values.get(DISPLAY).orElseThrow().rows().contains("Spots 0/18 here"));
        assertTrue(values.get(DISPLAY).orElseThrow().details().stream().noneMatch(row -> row.endsWith(" found")));
        chat(HoppityEggPatterns.FOUND.examples().getFirst());
        game.ticks(41);
        assertEquals(1L, values.get(VISITED).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertTrue(learned.isEmpty());
    }

    private Optional<String> label(int slot) {
        var menu = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu).map(Object::toString);
    }

    private void fastTravel() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Fast Travel"), 54));
        var items = new ArrayList<SlotItem>();
        for (String warp : List.of("hub", "barn", "garden"))
            items.add(new SlotItem(items.size() + 10, "minecraft:player_head", null, 1, GameText.of(warp),
                    List.of(GameText.of("/warp " + warp), GameText.of("Click to warp!"))));
        game.accept(new Facts.MenuContents(1, items));
    }

    @Test void fastTravelSaysHowManyAreLeft() {
        var spot = EggSpots.bundled().stream().filter(s -> s.island().equals("hub")).findFirst().orElseThrow();
        feet = spot.point();
        chat(HoppityEggPatterns.FOUND.examples().getFirst());
        game.ticks(60);
        fastTravel();
        assertTrue(label(10).orElseThrow().contains("14"), label(10).toString());
        assertTrue(label(11).orElseThrow().contains("15"));
        assertTrue(label(12).isEmpty(), "no eggs in the Garden");
        var settings = game.kernel().settings();
        settings.set(MENU, false);
        assertTrue(label(10).isEmpty());
        settings.set(MENU, true);
        assertTrue(label(10).isPresent());
        now += 120_000;
        fastTravel();
        assertTrue(label(10).isEmpty(), "the hunt is over");
    }
}
