package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** The guide, the team and the Next card together. */
class BossGuideTest {
    private static final String BONZO = "[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.";
    private static final String SADAN = "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!";
    private long now = 1_000_000;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = Stream.of("copilot", "teammates", "score", "boss_guide").map(s -> Id.of("dungeons." + s)).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> ids.contains(f.id())).toList()));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void team(String mine) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("         Party (3)",
                "[MVP+] Player1 (" + (mine.equals("Mage") ? "Archer" : "Mage") + " L)", "[VIP] Player2 (" + mine + " XL)",
                "[VIP] Player3 (" + (mine.equals("Healer") ? "Tank" : "Healer") + " XL)").map(GameText::of).toList()));
        game.accept(new Facts.Entities("Player2", 0, 70, 0, List.of()));
    }

    private void board(String floor, String time, String... health) {
        var lines = new ArrayList<>(List.of("The Catacombs (" + floor + ")", "Time Elapsed: " + time, "Cleared: 10%"));
        // Everybody but the player.
        lines.addAll(health.length > 0 ? List.of(health) : List.of("[M] Player1 10,000❤", "[H] Player3 10,000❤"));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines.stream().map(GameText::of).toList()));
    }

    private void pass(double seconds) {
        for (int i = 0; i < seconds * 20; i++) {
            now += 50;
            game.ticks(1);
        }
    }

    private String next() { return values.get(DungeonCopilot.TEXT).orElse(""); }

    private boolean detail(String text) { return values.get(DungeonCopilot.CARD).orElseThrow().toString().contains(text); }

    @Test void bonzoTwice() {
        team("Berserk");
        board("F1", "2m 0s");
        game.accept(chat(BONZO));
        pass(1.5);
        assertEquals("Bonzo within 10s", next());
        pass(10.5);
        assertEquals("Kill Bonzo", next());
        assertTrue(detail("He comes back once"));
        game.accept(chat("[BOSS] Bonzo: Oh noes, you got me.. what ever will I do?!"));
        pass(1);
        assertEquals("", next(), "nothing to hit");
        game.accept(chat("[BOSS] Bonzo: Oh I'm dead!"));
        pass(1.2);
        assertEquals("Bonzo within 3s", next());
        pass(4);
        assertEquals("Kill Bonzo again", next());
        game.accept(chat(SplitCues.END.examples().getFirst()));
        pass(3);
        assertEquals("", next());
    }

    @Test void scarfOnBothDifficulties() {
        for (var floor : List.of("F2", "M2")) {
            boolean master = floor.equals("M2");
            team("Tank");
            board(floor, "2m 0s");
            game.accept(chat(SplitCues.START.examples().getFirst()));
            game.accept(chat("[BOSS] Scarf: This is where the journey ends for you, Adventurers."));
            pass(3);
            assertEquals("", next());
            game.accept(chat("[BOSS] Scarf: ARISE, MY CREATIONS!"));
            pass(6);
            assertEquals(master ? "Kill both Priests first" : "Kill the Priest first", next());
            game.accept(chat("[BOSS] Scarf: Those toys are not strong enough I see."));
            game.accept(chat("[BOSS] Scarf: Don't get too excited though."));
            pass(3);
            assertEquals("Scarf within 4s", next());
            pass(5);
            assertEquals(master ? "Kill 4 undead, then Scarf" : "Priest first, then Scarf", next());
            game.accept(chat(SplitCues.END.examples().getFirst()));
        }
    }

    @Test void sadanInMasterMode() {
        team("Mage");
        board("M6", "4m 0s");
        game.accept(chat(SADAN));
        pass(1);
        assertEquals("Kill Terracottas", next());
        assertTrue(detail("Gyrokinetic"));
        settings.set(BossGuide.CLASS_JOBS, false);
        pass(1);
        assertTrue(detail("1 s sooner"));
        game.accept(chat("[BOSS] Sadan: ENOUGH!"));
        pass(3);
        assertEquals("Giants within 5s", next());
        settings.set(BossGuide.COUNTDOWN, false);
        pass(1);
        assertEquals("", next());
        pass(5);
        assertEquals("Kill the giants", next());
        assertTrue(detail("They come back with Sadan"));
        game.accept(chat("[BOSS] Sadan: You did it. I understand now, you have earned my respect."));
        pass(13);
        assertEquals("Kill Sadan", next());
        settings.set(BossGuide.PHASES, false);
        pass(1);
        assertEquals("", next());
    }

    /** The hole closes when Sadan stands, so a warning after that comes too late. */
    @Test void theHoleIsNamedWhileItIsOpen() {
        team("Tank");
        board("F6", "4m 0s");
        game.accept(chat(SADAN));
        game.accept(chat("[BOSS] Sadan: You did it. I understand now, you have earned my respect."));
        pass(2);
        assertEquals("Sadan within 10s", next());
        assertTrue(detail("Whoever falls in the hole kills you too"));
        pass(11);
        assertEquals("Kill Sadan", next());
        assertFalse(detail("hole"));
    }

    /** The hint comes once, so it must not go to waste while Necron talks. */
    @Test void theUltimateWaitsForNecronToDrop() {
        team("Berserk");
        board("F7", "5m 0s");
        game.accept(chat("Ragnarok is ready to use! Press DROP to activate it!"));
        game.accept(chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"));
        game.accept(chat("[BOSS] Necron: You went further than any human before, congratulations."));
        pass(6);
        assertEquals("Kill Necron", next());
        assertTrue(values.get(BossGuide.ABILITY).isEmpty());
        game.accept(chat("[BOSS] Necron: I'm afraid, your journey ends now."));
        pass(2);
        assertTrue(values.get(BossGuide.ABILITY).isEmpty());
        pass(2);
        assertEquals("Use Ragnarok", next());
    }

    /** Back by way of the Dungeon Hub, as after a disconnect, with the profile lines of every warp. */
    @Test void goesOnAfterARejoinThroughTheHub() {
        game.warp("mini1A", "dungeon", "Mango", "0b1e2f34-0000-0000-0000-000000000000");
        team("Berserk");
        board("F6", "4m 0s");
        game.accept(chat(SADAN));
        game.accept(chat("[BOSS] Sadan: ENOUGH!"));
        pass(10);
        assertEquals("Kill the giants", next());
        game.warp("mini9Z", "dungeon_hub", "Mango", "0b1e2f34-0000-0000-0000-000000000000");
        pass(5);
        game.warp("mini1A", "dungeon", "Mango", "0b1e2f34-0000-0000-0000-000000000000");
        team("Berserk");
        board("F6", "4m 15s");
        pass(3);
        assertEquals("Kill the giants", next());
    }

    /** A disconnect in the middle of the fight. */
    @Test void goesOnAfterARejoin() {
        team("Berserk");
        board("F6", "4m 0s");
        game.accept(chat(SADAN));
        game.accept(chat("[BOSS] Sadan: ENOUGH!"));
        pass(10);
        assertEquals("Kill the giants", next());
        game.accept(new Facts.Connection(false));
        pass(5);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dungeon", null));
        team("Berserk");
        board("F6", "4m 15s");
        pass(3);
        assertEquals("Kill the giants", values.get(BossStep.KEY).orElseThrow().text());
        // The next run starts clean.
        game.accept(new Facts.Location("mini9Z", "SKYBLOCK", null, "dungeon", null));
        board("F6", "1s");
        pass(1);
        assertTrue(values.get(BossStep.KEY).isEmpty());
    }

    @Test void theUltimateIsNamedOnce() {
        team("Berserk");
        board("F1", "2m 0s");
        game.accept(chat("Ragnarok is ready to use! Press DROP to activate it!"));
        pass(2);
        assertTrue(values.get(BossGuide.ABILITY).isEmpty(), "not while clearing");
        game.accept(chat(BONZO));
        pass(5);
        assertEquals("Bonzo within 7s", next(), "not before he can be hit");
        pass(7.5);
        assertEquals("Use Ragnarok", next());
        pass(8);
        assertEquals("Kill Bonzo", next());
        game.accept(chat("Rapid Fire is ready to use! Press DROP to activate it!"));
        pass(2);
        assertEquals("Kill Bonzo", next(), "that is another class");
    }

    @Test void theArchersUltimateHasTwoNames() {
        for (String name : List.of("Rapid Fire", "Machine Gun Bow")) {
            var hint = new ClassHint();
            var ready = BossGuidePatterns.ULTIMATE_READY.compiled().matcher(name + " is ready to use! Press DROP to activate it!");
            assertTrue(ready.matches());
            hint.ready(ready.group("ability"));
            assertEquals("Use " + name, hint.next(DungeonClass.ARCHER, true, true, 0, 100, 0));
        }
    }

    @Test void wishForLowTeammates() {
        team("Healer");
        board("F6", "2m 0s", "[M] Player1 10,000❤", "[T] Player3 10,000❤");
        game.accept(chat("Wish is ready to use! Press DROP to activate it!"));
        pass(1);
        assertTrue(values.get(BossGuide.ABILITY).isEmpty());
        board("F6", "2m 1s", "[M] Player1 1,000❤", "[T] Player3 10,000❤");
        pass(1);
        assertEquals("Use Wish", next(), "in a room, too");
        board("F6", "2m 2s", "[M] Player1 10,000❤", "[T] Player3 10,000❤");
        pass(1);
        board("F6", "2m 3s", "[M] Player1 1,000❤", "[T] Player3 10,000❤");
        pass(1);
        assertTrue(values.get(BossGuide.ABILITY).isEmpty(), "used, or not wanted");
    }

    @Test void guardiansCall() {
        var plain = new BossPhase.Guardians(null, false, "laser", "chaos", 4L, 4L, false);
        assertEquals("Lower all 4 guardians", guardians(plain));
        assertEquals("Hit Chaos", guardians(new BossPhase.Guardians(null, false, "laser", "chaos", 4L, 4L, true)));
        assertEquals("Kill all 4 now", guardians(new BossPhase.Guardians(null, true, "laser", "chaos", 4L, 4L, false)));
        assertEquals("Finish the others · 7s", guardians(new BossPhase.Guardians(61L, true, "laser", "chaos", 4L, 3L, false)));
        assertNull(BossPhase.GUARDIANS.step(false, null, 10, new BossPhase.Facts(new BossPhase.Guardians(null, false, null, null, 4L, 0L, false), null)));
    }

    private static String guardians(BossPhase.Guardians now) {
        return BossPhase.GUARDIANS.step(false, null, 10, new BossPhase.Facts(now, null)).text();
    }

    @Test void thornFollowsTheBear() {
        assertEquals("Kill animals", thorn(false, null, new BossPhase.Bear("", null, false)).text());
        assertEquals("Kill animals · 11 left", thorn(false, null, new BossPhase.Bear("kills", 11L, false)).text());
        assertEquals("You stun Thorn", thorn(true, DungeonClass.HEALER, new BossPhase.Bear("kills", 11L, false)).detail());
        assertEquals("Then the Spirit Bear comes", thorn(false, DungeonClass.HEALER, new BossPhase.Bear("kills", 11L, false)).detail());
        assertEquals("Kill the Spirit Bear", thorn(false, null, new BossPhase.Bear("up", null, false)).text());
        assertEquals("Shoot Thorn", thorn(false, null, new BossPhase.Bear("up", null, true)).text());
    }

    private static BossStep thorn(boolean master, DungeonClass cls, BossPhase.Bear bear) {
        return BossPhase.THORN.step(master, cls, 10, new BossPhase.Facts(null, bear));
    }

    @Test void everyLineIsShort() {
        var classes = new ArrayList<>(List.of(DungeonClass.values()));
        classes.add(null);
        for (var phase : BossPhase.values()) for (var cls : classes) for (boolean master : new boolean[] {false, true}) {
            for (var state : List.of("", "spawning", "up")) {
                var step = phase.step(master, cls, 7, new BossPhase.Facts(new BossPhase.Guardians(100L, false, "reinforced", "healthy", 4L, 3L, true),
                        new BossPhase.Bear(state, 30L, false)));
                assertTrue(step.text().length() <= 26, step.text());
                assertTrue(step.detail().length() <= 45, step.detail());
                assertTrue(phase.waiting(cls).length() <= 45, phase.waiting(cls));
            }
        }
    }

    /** A lost run ends with its score alone, and the team stays in the room for a while. */
    @Test void aLostFightIsOver() {
        team("Berserk");
        board("F1", "2m 0s");
        game.accept(chat(BONZO));
        pass(12);
        assertEquals("Kill Bonzo", next());
        game.accept(chat("                         Team Score: 112 (D)"));
        pass(3);
        assertEquals("", next());
    }

    /** The countdown to the bear is a feature of its own. These tests run without it. */
    @Test void thornWithoutTheBearCountdown() {
        game.services().setBlockChanges(new BlockChanges() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
        });
        team("Berserk");
        board("F4", "2m 0s");
        game.accept(chat("[BOSS] Thorn: Welcome Adventurers! I am Thorn..."));
        pass(16);
        assertEquals("Kill animals · 25 left", next());
        game.kernel().events().post(new BlockChanged(BearLamps.COAL, BearLamps.LIGHT, new Vec3(7, 77, 34), now));
        pass(1.5);
        assertEquals("Spirit Bear is coming", next());
        pass(4);
        assertEquals("Kill the Spirit Bear", next());
        assertTrue(values.get(SpiritBear.CARD).isEmpty());
        assertEquals(List.of(), game.said());
    }
}
