package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DungeonCopilotPatterns;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** The real map, team, copilot and roles together. */
class SpeedrunRolesTest {
    private static final Vec3 IN_ZERO = new Vec3(-185, 70, -185), IN_ONE = new Vec3(-153, 70, -185);
    private long now;
    private long version = 1;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private MapPicture picture;
    private Vec3 feet = IN_ZERO;
    private float yaw;
    private final MapFixtures map = new MapFixtures().tile(0, GREEN).tile(1, 63).tile(2, 85);

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = List.of("copilot", "teammates", "score", "map", "roles", "door_keys", "blood").stream().map(s -> Id.of("dungeons." + s)).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> ids.contains(f.id())).toList()));
        game.services().setDungeonMaps(new DungeonMaps() {
            @Override public boolean available() { return true; }
            @Override public Optional<MapPicture> latest() { return Optional.ofNullable(picture); }
            @Override public io.github.maltenn.skyblockultimate.api.event.Subscription watch() { return () -> {}; }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public boolean available() { return true; }
            @Override public Optional<Look> look() { return Optional.of(new Look(yaw, 0)); }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        // A Wither door between the second room and the unopened one.
        map.fill(map.layout.left(0) + 16, map.layout.top(0) + 6, 4, 4, 63);
        map.fill(map.layout.left(1) + 16, map.layout.top(1) + 6, 4, 4, BLACK);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void team(String mine) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, java.util.stream.Stream.of("         Party (3)",
                "[MVP+] Player1 (Mage L)", "[VIP] Player2 (" + mine + " XL)", "[VIP] Player3 (Healer XL)").map(GameText::of).toList()));
    }

    private void board(String time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), java.util.stream.Stream.of("The Catacombs (F7)",
                "Time Elapsed: " + time, "Cleared: 10%", "[M] Player1 1,234❤", "[H] Player3 1,234❤").map(GameText::of).toList()));
    }

    private void in(int tile, Vec3 feet) {
        map.markers.removeIf(m -> m.type().equals("frame"));
        map.mark(tile, "frame");
        picture = map.picture(++version);
        game.accept(new Facts.Entities("Player2", feet.x(), feet.y(), feet.z(), List.of()));
        this.feet = feet;
        wait(50);
    }

    private void wait(int ticks) {
        for (int i = 0; i < ticks; i++) {
            now += 50;
            game.ticks(1);
        }
    }

    private String next() { return values.get(DungeonCopilot.TEXT).orElse(""); }

    private long lines() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Line.class::isInstance).count();
    }

    @Test void fromTheLobbyToTheKey() {
        team("Archer");
        board("0s");
        game.accept(chat(DungeonCopilotPatterns.COUNTDOWN.examples().getFirst()));
        game.accept(chat("Player2 is now ready!"));
        wait(30);
        assertEquals("Blood rush", next());
        assertTrue(values.get(DungeonCopilot.CARD).orElseThrow().toString().contains(SpeedrunRole.RUSH.job));

        board("5s");
        game.accept(chat(SplitCues.START.examples().getFirst()));
        in(0, IN_ZERO);
        assertEquals("rush", values.get(SpeedrunRoles.CURRENT).orElseThrow());
        assertEquals("Go to the key room", next());
        assertEquals(1, values.get(SpeedrunRoles.MARK).orElseThrow());
        assertTrue(values.get(DungeonMap.CARD).orElseThrow().toString().contains("◆"));
        assertEquals(1, lines(), "through the open door");
        settings.set(SpeedrunRoles.LINE, false);
        settings.set(SpeedrunRoles.MAP_MARK, false);
        wait(10);
        assertEquals(0, lines());
        assertFalse(values.get(DungeonMap.CARD).orElseThrow().toString().contains("◆"));

        in(1, IN_ONE);
        assertEquals("Clear this room for the key", next());
        // The Healer is the one at the doors.
        game.accept(chat("A Wither Key was picked up!"));
        wait(50);
        assertEquals("Leap to Player3", next());
    }

    private String under() { return values.get(DungeonCopilot.AIM).map(Object::toString).orElse(""); }

    /** The way as a waypoint: a mark at the door, words for a moment, then only the direction while it is out of view. */
    @Test void theNextStepIsAWaypoint() {
        team("Archer");
        board("5s");
        game.accept(chat(SplitCues.START.examples().getFirst()));
        in(0, IN_ZERO);
        assertEquals("Go to the key room", next());
        var mark = game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(l -> l.text().equals("Go to the key room")).findFirst().orElseThrow();
        assertEquals(SpeedrunRoles.door(0).add(0, 2.5, 0), mark.position(), "the first door of the way");
        assertEquals(1, lines(), "one line, that of the role");
        assertTrue(under().contains("Go to the key room"), under());
        // The door is to the east; looking south it is on the left, out of view.
        wait(120);
        assertFalse(under().contains("Go to the key room"), "the words rest");
        assertTrue(under().contains(" m"), under());
        yaw = -90;
        wait(5);
        assertEquals("", under(), "in view: the mark itself says it");
        settings.set(DungeonCopilot.STYLE, CopilotView.STRIP);
        yaw = 0;
        wait(5);
        assertEquals("", under());
        assertTrue(game.services().worldShapes().shapes().stream().noneMatch(s -> s instanceof Shape.Label l && l.text().equals("Go to the key room")), "a strip marks nothing");
        assertTrue(values.get(DungeonCopilot.CARD).orElseThrow().toString().contains("Blood rush"));
    }

    @Test void aPickedRoleWins() {
        team("Tank");
        board("5s");
        game.accept(chat(SplitCues.START.examples().getFirst()));
        in(1, IN_ONE);
        assertEquals("small", values.get(SpeedrunRoles.CURRENT).orElseThrow());
        assertEquals("Clear this room", next());
        assertEquals("Role: Small branch (by class). " + SpeedrunRole.SMALL.job + ".", command(""));
        assertEquals("Role: Doors. " + SpeedrunRole.DOOR.job + ".", command("Door"));
        wait(50);
        assertEquals("Wait at the Wither door", next());
        assertEquals("Role: by class, floor and party.", command("auto"));
        assertTrue(command("healer").startsWith("No role called \"healer\". Choose auto, camp"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        wait(5);
        assertTrue(values.get(SpeedrunRoles.CURRENT).isEmpty());
        assertEquals(0, lines());
    }

    /** The party agrees on roles before anybody is in the dungeon. */
    @Test void aRoleCanBePickedOutsideADungeon() {
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "dungeon_hub", null));
        wait(5);
        assertEquals("Role: Doors. " + SpeedrunRole.DOOR.job + ".", command("door"));
        assertEquals("Role: Doors. " + SpeedrunRole.DOOR.job + ".", command(""));
        assertTrue(values.get(SpeedrunRoles.CURRENT).isEmpty());
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dungeon", null));
        team("Archer");
        board("5s");
        in(1, IN_ONE);
        assertEquals("Wait at the Wither door", next());
    }

    /** Nothing of the old role is left, also while the map puts the player between two rooms. */
    @Test void aNewRoleDropsTheOldStep() {
        team("Archer");
        board("5s");
        in(1, IN_ONE);
        assertEquals("Clear this room for the key", next());
        // A step into the room nobody has opened yet.
        in(2, new Vec3(-121, 70, -185));
        assertEquals("Clear this room for the key", next(), "between two rooms the step holds");
        command("small");
        wait(50);
        assertNotEquals("Clear this room for the key", next());
    }

    /** With the score check off nobody is kept in the dungeon once Blood is done, with a role or without. */
    @Test void withoutTheScoreCheckBloodDoneMeansTheBoss() {
        settings.set(DungeonCopilot.PUZZLES, false);
        team("Berserk");
        board("5s");
        in(1, IN_ONE);
        assertEquals("Clear this room", next());
        game.accept(chat(DungeonCallouts.BLOOD_DONE.examples().getFirst()));
        wait(50);
        assertEquals("Clear this room", next(), "the score still lacks something");
        settings.set(DungeonCopilot.SCORE_CHECK, false);
        wait(50);
        assertEquals("Enter the boss", next());
    }

    /** One line at a time: the one the player asked for by name. The door guide does not step in meanwhile. */
    @Test void theLineWaitsForOneThePlayerAskedFor() {
        team("Archer");
        board("5s");
        in(0, IN_ZERO);
        assertEquals(1, lines());
        var asked = game.kernel().services().get(GuideLines.class).join(Id.of("test.asked"), GuideLines.Rank.ASKED, () -> {});
        asked.lead(true);
        wait(5);
        assertEquals(0, lines());
        assertEquals("Go to the key room", next());
        assertTrue(values.get(SpeedrunRoles.MARK).isPresent());
        asked.close();
        wait(5);
        assertEquals(1, lines());
    }

    private String command(String input) {
        return game.services().modCommands().run("role " + input).text();
    }

    @Test void noLineWhereMapAndGroundDisagree() {
        team("Archer");
        board("5s");
        in(0, IN_ONE);
        assertEquals("Go to the key room", next());
        assertEquals(0, lines());
    }

    /** Boss jobs need no map: what other features know is enough. */
    @Test void bossJobs() {
        team("Berserk");
        board("5m");
        wait(10);
        try (var split = values.publish(DungeonSplits.SPLIT); var section = values.publish(GoldorTasks.SECTION);
                var tasks = values.publish(BossJobs.Tasks.KEY); var state = values.publish(GoldorTasks.STATE)) {
            game.accept(chat(SplitCues.ENTRY.examples().getLast()));
            split.set("Maxor");
            wait(50);
            assertEquals("Right crystal, twice", next());
            split.set("Terminals");
            state.set("working");
            section.set(2L);
            tasks.set(new BossJobs.Tasks(List.of(new BossJobs.Open(2, GoldorBoard.Kind.TERMINAL, 5, "Terminal 5", 14.2))));
            wait(50);
            assertEquals("Yours: Terminal 5 · 14 m", next());
            settings.set(SpeedrunRoles.BOSS_JOBS, false);
            wait(50);
            assertEquals("", next());
        }
    }

    @Test void crystals() {
        team("Berserk");
        board("5m");
        wait(10);
        try (var split = values.publish(DungeonSplits.SPLIT)) {
            game.accept(chat(SplitCues.ENTRY.examples().getLast()));
            split.set("Maxor");
            wait(50);
            game.accept(chat("Player2 picked up an Energy Crystal!"));
            now += 5_000;
            wait(50);
            assertEquals("Place your crystal", next());
            game.accept(new Facts.Title(GameText.of("1/2 Energy Crystals are now active!"), true));
            wait(50);
            assertEquals("Right crystal, twice", next());
            game.accept(chat("[BOSS] Maxor: THAT BEAM! IT HURTS! IT HURTS!!"));
            wait(50);
            assertEquals("Right crystal again", next());
        }
    }

    private void off(String feature) {
        settings.set(Setting.toggle("dungeons." + feature + ".enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
    }

    /** The Team card is a card. Who plays what is known without it. */
    @Test void theTeamCardOffKeepsTheRole() {
        off("teammates");
        team("Archer");
        board("5s");
        in(0, IN_ZERO);
        assertEquals("rush", values.get(SpeedrunRoles.CURRENT).orElse(""));
        assertEquals("Go to the key room", next());
        assertEquals("archer", values.get(Teammates.MY_CLASS).orElseThrow());
        assertTrue(values.get(TeamCard.KEY).isEmpty());
        // Whoever keeps the reading going can go off, too.
        off("copilot");
        wait(5);
        assertEquals("rush", values.get(SpeedrunRoles.CURRENT).orElse(""));
        off("roles");
        off("map");
        wait(5);
        assertTrue(values.get(MapMarks.ROSTER).isEmpty(), "nobody asks any more");
    }

    @Test void theDoorMarksOffStillCountsKeys() {
        off("door_keys");
        command("door");
        team("Healer");
        board("5s");
        in(1, IN_ONE);
        assertEquals("Wait at the Wither door", next());
        // One key, two lines.
        game.accept(chat("A Wither Key was picked up!"));
        game.accept(chat("Player1 has obtained Wither Key!"));
        wait(50);
        assertEquals("Open the Wither door", next());
        game.accept(chat("Player1 opened a WITHER door!"));
        wait(50);
        assertEquals("Wait at the Wither door", next());
        // Picked up out of hearing or before a rejoin: the sidebar still tells.
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), java.util.stream.Stream.of("The Catacombs (F7)",
                "Keys: ■ ✗ ■ 1x", "Time Elapsed: 9s", "Cleared: 10%").map(GameText::of).toList()));
        wait(50);
        assertEquals("Open the Wither door", next());
        assertTrue(values.get(DoorKeys.WITHER_KEYS).isEmpty());
    }

    /** The split times are a card, too. These tests run without them. */
    @Test void bossJobsWithoutTheSplits() {
        team("Berserk");
        board("5m");
        wait(10);
        game.accept(chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"));
        wait(50);
        assertEquals("Right crystal, twice", next());
        game.accept(chat(SplitCues.MAXOR.cue().examples().getFirst()));
        wait(50);
        assertEquals("Prepare the lights", next());
        game.accept(chat(SplitCues.STORM.cue().examples().getFirst()));
        wait(50);
        assertEquals("", next());
    }
}
