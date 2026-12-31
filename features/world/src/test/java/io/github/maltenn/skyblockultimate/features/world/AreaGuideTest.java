package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.AreaGuide.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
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

class AreaGuideTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Vec3 feet = new Vec3(.5, 60.5, .5);
    private long now;
    private final List<Map<String, Object>> points = new ArrayList<>(), guides = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private static final String FOREST = "hub|Forest|e 200 60 0 Village;e 300 60 0 Farm|";

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        settings = game.kernel().settings();
        settings.set(GuideLine.NOTIFY, true);
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(NEW_POINT, points::add);
        game.services().triggers().listen(GUIDE, guides::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
    }

    private void warp(String mode) {
        game.warp("mini2B", mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private void tick(long ms) {
        now += ms;
        game.ticks(20);
    }

    private String run(String input) {
        var reply = game.services().modCommands().run("area " + input);
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private String error(String input) {
        var reply = game.services().modCommands().run("area " + input);
        assertFalse(reply.done(), reply.text());
        return reply.text();
    }

    @Test
    void commands() {
        // Only the player's own areas count on the Alpha network: its map can be newer.
        game.accept(new Facts.HypixelHello("ALPHA"));
        area("Village");
        assertEquals("No areas known here yet. Walk through them once.", run("near"));
        assertEquals("You are in Village", run("village"));
        settings.set(LEARNED, FOREST + "\nhub|Farm||i 100 60 0\nhub|Village||i 1 60 0");
        assertEquals("Farm ~100 m E · Forest ~200 m E", run("near"));
        assertEquals(List.of("area Village", "area Farm", "area Forest", "area off", "area forget "),
                game.services().modCommands().suggest("area "));
        assertEquals("Which one? Forest, Farm", error("f"));
        assertEquals("No place called \"x\". Type /sbu area to search the list", error("x"));
        assertEquals("", run("for"));
        assertTrue(run("near").startsWith("To Forest · ~200 m"));
        assertEquals("command", guides.getFirst().get("source"));
        assertEquals("", run("stop"));
        assertEquals("No line to end. Pick a place with /sbu area", run("off"));
        assertEquals("", run("farm"));
        assertEquals("", run("off"));
        assertEquals("Forgot Farm", run("forget farm"));
        assertEquals(2L, values.get(KNOWN).orElseThrow());
        feet = null;
        assertEquals("Position unknown, try again", error("forest"));
        settings.set(Setting.toggle("world.guide_line.enabled", true), false);
        assertEquals("Turn on My own guide line first: /sbu settings my own guide line", error("forest"));
    }

    @Test
    void learningAndSaveCadence() {
        settings.set(ENTER, true);
        area("Village");
        tick(3000);
        assertTrue(lines.isEmpty());
        assertEquals(false, points.getFirst().get("entrance"));
        feet = new Vec3(25, 60, 0);
        area("Forest");
        assertEquals(true, points.getLast().get("entrance"));
        assertEquals(List.of("Entered Forest"), lines);
        tick(26000);
        assertEquals("", settings.get(LEARNED));
        assertEquals("Village", values.get(NEAREST).orElseThrow());
        assertEquals(25L, values.get(DISTANCE).orElseThrow());
        tick(1000);
        assertTrue(settings.get(LEARNED).contains("Forest|e 25 60 0 Village"));
        settings.set(LEARN, false);
        area("Farm");
        tick(4000);
        assertEquals(2, points.size());
        assertEquals("", run("village"));
    }

    @Test
    void liveModesPersistAcrossRestart() {
        for (String mode : List.of("combat_3", "mining_3")) {
            warp(mode);
            area("Camp");
            tick(3000);
            String id = mode.equals("combat_3") ? "the_end" : "dwarven_mines";
            assertEquals(id, points.getLast().get("island"));
            warp(id);
            area("Town");
            feet = new Vec3(feet.x() + 20, 60, 0);
            run("camp");
            assertEquals("Camp", values.get(TARGET).orElseThrow());
            assertEquals(1, game.services().waypoints().on(id).size());
        }
    }

    @Test
    void switchesQuietlyAndEndsOnAreaEntry() {
        settings.set(LEARNED, FOREST);
        area("Village");
        run("forest");
        int count = game.alerts().size();
        feet = new Vec3(257.5, 60.5, .5);
        tick(1000);
        assertEquals(200, game.services().waypoints().on("hub").getFirst().x());
        feet = new Vec3(258.5, 60.5, .5);
        tick(1000);
        assertEquals(300, game.services().waypoints().on("hub").getFirst().x());
        assertEquals(count, game.alerts().size());
        assertEquals(1, guides.size());
        area("Forest");
        assertEquals(List.of("Arrived · Forest"), lines);
        empty();
    }

    private void empty() {
        assertTrue(values.get(TARGET).isEmpty());
        assertFalse(values.get(GuideLine.ACTIVE).orElse(false));
        assertTrue(game.services().waypoints().on("hub").isEmpty());
    }

    @Test
    void manualLineTakesOver() {
        settings.set(LEARNED, FOREST);
        run("Forest");
        game.services().triggers().fire(GuideLine.COMMAND, Map.of("text", "50 60 0 Test"));
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        assertEquals("No line to end. Pick a place with /sbu area", run("off"));
        assertEquals("Test", values.get(GuideLine.NAME).orElseThrow());
    }

    @Test
    void stalePointIsRemovedAfterSidebarGrace() {
        settings.set(LEARNED, FOREST);
        area("Village");
        run("forest");
        feet = new Vec3(200, 60, 0);
        game.ticks(1);
        empty();
        tick(2999);
        assertTrue(run("near").contains("Forest ~1 m"));
        tick(1);
        assertTrue(run("near").contains("Forest ~101 m"));
    }

    @Test
    void warpCardUsesTemporaryPoint() {
        settings.set(LEARNED, FOREST);
        settings.set(WarpSuggest.LEARNED, "castle 202 60 0 1");
        run("forest");
        game.ticks(40);
        assertEquals("castle", values.get(WarpSuggest.SUGGESTION).orElseThrow());
    }

    @Test
    void warpClearsLineAndFirstReadIsSilent() {
        settings.set(LEARNED, FOREST);
        settings.set(ENTER, true);
        run("forest");
        int alerts = game.alerts().size();
        warp("combat_3");
        tick(5000);
        area("Camp");
        empty();
        assertTrue(points.isEmpty());
        assertTrue(lines.isEmpty());
        assertEquals(alerts, game.alerts().size());
        assertEquals("Forest is on another island · /warp hub", run("forest"));
        warp("hub");
        area("None");
        empty();
        area("Village");
        tick(1000);
        assertEquals("Forest", values.get(TARGET).orElseThrow());
        assertEquals("arrived_by_warp", guides.getLast().get("source"));
        warp("hub");
        area("Village");
        tick(1000);
        empty();
        assertEquals(2, guides.size());
        assertEquals(1L, values.get(KNOWN).orElseThrow());
    }

    @Test
    void theFirstLandingHasToBeWorthTheTryToo() {
        settings.set(LEARNED, FOREST);
        // Castle is closer by 20, but nobody knows whether the player has it. The landing at the crypt was used.
        settings.set(WarpSuggest.LANDINGS, "castle 190 60 0");
        settings.set(WarpSuggest.LEARNED, "crypt 170 60 0 1");
        warp("combat_3");
        assertEquals("Forest is on another island · /warp crypt", run("forest"));
        settings.set(WarpSuggest.LEARNED, "crypt 100 60 0 1");
        assertEquals("Forest is on another island · /warp castle", run("forest"));
    }

    @Test
    void wishExpiresOrIsCancelled() {
        settings.set(LEARNED, FOREST);
        settings.set(WarpSuggest.LANDINGS, "castle 210 60 0;hub 0 60 0");
        for (boolean cancel : List.of(false, true)) {
            warp("combat_3");
            assertEquals("Forest is on another island · /warp castle", run("forest"));
            if (cancel) run("near");
            else now += 120001;
            warp("hub");
            area("Village");
            tick(1000);
            empty();
        }
        assertTrue(guides.isEmpty());
    }

    @Test
    void alphaAndSkippedIslandsStayQuiet() {
        settings.set(ENTER, true);
        warp("dynamic");
        area("Camp");
        tick(4000);
        area("Town");
        warp("hub");
        game.accept(new Facts.HypixelHello("ALPHA"));
        area("Village");
        tick(4000);
        area("Forest");
        tick(4000);
        assertTrue(lines.isEmpty());
        assertTrue(points.isEmpty());
        assertEquals("", settings.get(LEARNED));
    }

    @Test
    void lockedLandingIsSkippedAndWishWaitsForFeet() {
        settings.set(LEARNED, FOREST);
        settings.set(WarpSuggest.LEARNED, "hub 200 60 0 1;hub LOCKED");
        warp("combat_3");
        assertEquals("Forest is on another island · /warp museum", run("forest"));
        warp("hub");
        feet = null;
        area("Village");
        tick(1000);
        empty();
        feet = new Vec3(0, 60, 0);
        tick(1000);
        assertEquals("Forest", values.get(TARGET).orElseThrow());
    }

    @Test
    void listAndAmbiguityLimits() {
        game.accept(new Facts.HypixelHello("ALPHA"));
        settings.set(LEARNED, "hub|Hill A||i 60 60 0\nhub|Hill B||i 30 60 0\nhub|Hill C||i 20 60 0\n"
                + "hub|Hill D||i 10 60 0\nhub|Hill E||i 40 60 0\nhub|Hill F||i 50 60 0");
        assertEquals("Which one? Hill A, Hill B, Hill C, Hill D", error("hill"));
        assertEquals("Hill D ~10 m E · Hill C ~20 m E · Hill B ~30 m E · Hill E ~40 m E · Hill F ~50 m E", run("near"));
    }

    @Test
    void otherIslands() {
        settings.set(LEARNED, "the_park|Jungle||i 0 50 0\nthe_end|Jungle||i 50 50 0\nother|Hill||i 30 60 0");
        assertEquals("Which one? Jungle (The Park), Jungle (The End)", error("jungle"));
        assertEquals("Hill (Other) is on another island", run("hill"));
        empty();
    }
}
