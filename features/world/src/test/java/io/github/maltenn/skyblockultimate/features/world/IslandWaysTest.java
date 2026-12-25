package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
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

/** The way on foot for a player without the warp. */
class IslandWaysTest {
    private static final Vec3 VILLAGE = new Vec3(.5, 77, -.5);
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Vec3 feet;
    private long now;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        arrive("hub", "Village", VILLAGE);
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void arrive(String mode, String area, Vec3 where) {
        game.warp("mini2B", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        feet = where;
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + area))));
        now += 4000;
        game.ticks(20);
    }

    private void access(String text) {
        game.kernel().services().get(Trackers.class).tracker(WarpSuggest.PROFILE).setLabel(LandingBook.ACCESS, text);
    }

    private String run(String input) {
        var reply = game.services().modCommands().run("area " + input);
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private void refuse(String typed) {
        game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, typed, List.of(), -1));
        game.accept(new Facts.Chat(GameText.of("You haven't unlocked this fast travel destination!"), false));
    }

    private String target() { return values.get(AreaGuide.TARGET).orElse(""); }

    /** Every step stands on ground our ways know, so the line can go around walls. */
    @Test
    void everyStepStartsWhereTheOneBeforeEnds() {
        int count = 0;
        for (var way : IslandWays.all()) {
            count++;
            assertTrue(way.at().valid(way.before()), way.label());
            assertTrue(way.label().length() <= 24, way.label());
            var steps = IslandWays.to(way.island());
            assertEquals("hub", steps.getFirst().before(), way.island());
            assertEquals(way, steps.getLast());
            assertFalse(WarpList.BUNDLED.towards(way.island()).isEmpty(), way.island());
            assertFalse(WarpList.BUNDLED.on(way.before()).isEmpty(), way.before());
            assertEquals(way.skill().isEmpty(), way.level() == 0, way.label());
        }
        assertEquals(16, count);
        assertEquals(List.of(), IslandWays.to("garden"));
    }

    /**
     * Patch 0.28 rebuilt the mines. The three steps through them are for the new map: Rhys is where our descent ends, and all
     * three are where the wiki pages of 0.28 put them (docs/game/guides/islands-and-travel-scrolls.md, "How to get there").
     */
    @Test
    void theStepsThroughTheMinesAreOfTheNewMap() {
        var rhys = IslandWays.to("dwarven_mines").getLast();
        assertEquals(List.of("gold_mine", "deep_caverns", "dwarven_mines"),
                IslandWays.to("dwarven_mines").stream().map(IslandWays.Way::island).toList());
        assertEquals(3, DescentWay.BUNDLED.size());
        for (var way : DescentWay.BUNDLED) {
            var end = way.route().stops().getLast().waypoint();
            assertTrue(rhys.at().distance(new Vec3(end.x(), end.y(), end.z())) <= 3, "the descent ends at " + end);
        }
        assertTrue(IslandWays.to("gold_mine").getLast().at().distance(new Vec3(-1, 65, -190)) <= 2, "pad beside Smelter Sienna");
        assertTrue(IslandWays.to("deep_caverns").getLast().at().distance(new Vec3(-12, 92, -317)) <= 2, "pad in the Golemforge");
        assertTrue(rhys.at().distance(new Vec3(-39.5, 12, -409.5)) <= 2, "Rhys in the Diamond Reserve");
    }

    @Test
    void whatOpensAnIsland() {
        var end = IslandWays.to("the_end").getLast();
        assertEquals("needs Combat 12", end.needs(Map.of()));
        assertEquals("needs Combat 12, you have 9", end.needs(Map.of("Combat", 9)));
        assertEquals("", end.needs(Map.of("Combat", 12)));
        var safari = IslandWays.to("safari").getLast();
        assertEquals("needs Hunting 15 and a Safari Ticket", safari.needs(Map.of()));
        assertEquals("needs a Safari Ticket", safari.needs(Map.of("Hunting", 20)));
        assertEquals("", IslandWays.to("dungeon_hub").getLast().needs(Map.of()));
    }

    @Test
    void aWarpThatMayWorkIsNamedAsBefore() {
        assertEquals("Vanessa is on another island \u00b7 /warp park", run("vanessa"));
        assertEquals("", target());
        access("park UNLOCKED");
        assertEquals("Vanessa is on another island \u00b7 /warp park", run("vanessa"));
    }

    @Test
    void leadsToThePadAndOnToThePlace() {
        access("park LOCKED");
        assertEquals("Vanessa is on another island \u00b7 no warp yet, so on foot: Pad to The Park"
                + " \u00b7 needs Foraging 1 and the Lumber Jack's quest", run("vanessa"));
        assertEquals("Pad to The Park", target());
        assertTrue(values.get(GuideLine.ACTIVE).orElse(false));
        var pad = IslandWays.to("the_park").getFirst().at();
        assertTrue(new AreaReach(game.kernel().services().get(WalkedPaths.class)).to(feet, pad).walked(), "a known way");
        assertTrue(run("near").startsWith("To Pad to The Park"));
        feet = new Vec3(pad.x() + .5, pad.y(), pad.z() + .5);
        game.ticks(20);
        assertEquals("", target(), "arrived");
        game.ticks(100);
        assertEquals("", target(), "and not led there again");
        arrive("foraging_1", "Birch Park", new Vec3(-300, 82, -10));
        assertEquals("Vanessa", target());
        assertEquals(List.of(), lines);
    }

    @Test
    void severalIslandsOneAfterTheOther() {
        access("end LOCKED;spider LOCKED");
        assertEquals("Pearl Dealer is on another island \u00b7 no warp yet, so on foot: Pad to Spider's Den"
                + " \u00b7 needs Combat 1 \u00b7 The End needs Combat 12", run("pearl dealer"));
        assertEquals("Pad to Spider's Den", target());
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("Pad to The End", target());
        assertEquals(List.of(), lines, "its condition was said at the start");
        arrive("combat_3", "The End", new Vec3(-500, 101, -275));
        assertEquals("Pearl Dealer", target());
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("", target(), "the way is over");
    }

    @Test
    void aWarpThatShortensTheWayComesFirst() {
        access("end LOCKED;spider UNLOCKED");
        assertEquals("Pearl Dealer is on another island \u00b7 no warp yet, so /warp spider first, then Pad to The End"
                + " \u00b7 needs Combat 12", run("pearl dealer"));
        assertEquals("", target());
        arrive("garden", "The Garden", new Vec3(0, 71, 0));
        assertEquals("", target());
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("Pad to The End", target());
    }

    @Test
    void aRefusedWarpLeadsToo() {
        refuse("/warp end");
        assertEquals("Pad to Spider's Den", target());
        assertEquals(List.of("Pad to Spider's Den \u00b7 needs Combat 1 \u00b7 The End needs Combat 12"), lines);
        assertTrue(game.alerts().stream().noneMatch(alert -> alert.startsWith("chat ")), "the chat line is about the scroll");
        assertEquals("", run("off"));
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("", target(), "off is off for the whole way");
    }

    /** Nobody asked for that line: it is for this island, and no way goes on from the next one. */
    @Test
    void theLineOfARefusalEndsWithTheIsland() {
        refuse("/warp end");
        assertEquals("Pad to Spider's Den", target());
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("", target(), "nothing was asked for");
        assertFalse(values.get(GuideLine.ACTIVE).orElse(false));
        arrive("hub", "Village", VILLAGE);
        assertEquals("", target(), "and it does not come back");
        assertEquals(1, lines.size());
    }

    /** With a skill that is known to be too low the pad sends them back: say what is missing, lead nowhere. */
    @Test
    void aRefusalWithASkillTooLowOnlySaysSo() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Area: Hub"), GameText.of("Skills:"), GameText.of(" Combat 9: 50%"))));
        refuse("/warp end");
        assertEquals("", target());
        assertFalse(values.get(GuideLine.ACTIVE).orElse(false));
        assertEquals(List.of("The End needs Combat 12, you have 9"), lines);
        // A place they ask for is still answered with the whole way.
        assertEquals("Pearl Dealer is on another island \u00b7 no warp yet, so on foot: Pad to Spider's Den"
                + " \u00b7 The End needs Combat 12, you have 9", run("pearl dealer"));
        assertEquals("Pad to Spider's Den", target());
    }

    @Test
    void aRefusedWarpLeavesTheLineThePlayerAskedFor() {
        game.services().triggers().fire(GuideLine.COMMAND, Map.of("text", "50 60 0 Test"));
        assertEquals("Test", values.get(GuideLine.NAME).orElse(""));
        refuse("/warp end");
        assertEquals("Test", values.get(GuideLine.NAME).orElse(""), "their own line stays");
        assertEquals("", target());
        assertEquals(List.of("Pad to Spider's Den \u00b7 needs Combat 1 \u00b7 The End needs Combat 12"), lines);
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("", target(), "and no way begins later");
    }

    @Test
    void theRefusalOfAShortCommandCounts() {
        game.services().commandAliases().used(new CommandAliases.Use("park", "warp park"));
        game.accept(new Facts.Chat(GameText.of("You haven't unlocked this fast travel destination!"), false));
        assertEquals("Pad to The Park", target());
    }

    @Test
    void aRefusedWarpKeepsThePlaceAskedFor() {
        assertEquals("Vanessa is on another island \u00b7 /warp park", run("vanessa"));
        refuse("/warp park");
        assertEquals("Pad to The Park", target());
        arrive("foraging_1", "Birch Park", new Vec3(-300, 82, -10));
        assertEquals("Vanessa", target());
    }

    @Test
    void staysQuietWithoutAQuestion() {
        access("end LOCKED;spider LOCKED;park LOCKED");
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("", target());
        // Nobody sent a warp, one that is on this island, and one with the line switched off.
        game.accept(new Facts.Chat(GameText.of("You haven't unlocked this fast travel destination!"), false));
        refuse("/warp top");
        settings.set(Setting.toggle("world.guide_line.enabled", true), false);
        refuse("/warp end");
        assertEquals("", target());
        assertEquals(List.of(), lines);
    }

    @Test
    void anotherLineOrTenMinutesEndIt() {
        access("end LOCKED;spider LOCKED");
        run("pearl dealer");
        game.services().triggers().fire(GuideLine.COMMAND, Map.of("text", "50 60 0 Test"));
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("", target());
        arrive("hub", "Village", VILLAGE);
        run("pearl dealer");
        now += 600_001;
        arrive("combat_1", "Spider's Den", new Vec3(-200, 84, -230));
        assertEquals("", target());
    }
}
