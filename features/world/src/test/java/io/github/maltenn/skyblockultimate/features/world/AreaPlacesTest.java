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
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Place;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The places that come with the mod, for a player who has been nowhere. */
class AreaPlacesTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Vec3 feet;
    private long now;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        settings = game.kernel().settings();
        settings.set(GuideLine.NOTIFY, true);
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        arrive("hub", "Village", at("hub", "Village", 0));
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private static Place place(String island, String name, Kind... kinds) {
        return AreaPlaces.on(island).stream().filter(p -> p.name().equals(name) && (kinds.length == 0 || p.kind() == kinds[0]))
                .findFirst().orElseThrow(() -> new AssertionError(name));
    }

    private static Vec3 at(String island, String name, int number, Kind... kinds) {
        Point p = place(island, name, kinds).points().get(number);
        return new Vec3(p.x() + .5, p.y(), p.z() + .5);
    }

    private void arrive(String mode, String area, Vec3 where) {
        game.warp("mini2B", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        feet = where;
        area(area);
        tick(4000);
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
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

    private String target() { return values.get(TARGET).orElse(""); }

    @Test
    void theFileHoldsWhatItSays() {
        var seen = new HashSet<String>();
        for (String island : AreaPlaces.islands()) {
            for (Place place : AreaPlaces.on(island)) {
                String text = island + " " + place.name();
                assertTrue(seen.add(text + place.kind()), text);
                assertFalse(place.name().contains("§") || place.name().equals("no_area") || place.name().isBlank(), text);
                assertFalse(place.points().isEmpty(), text);
                for (Point point : place.points()) assertTrue(point.valid(island), text);
            }
        }
        assertFalse(AreaPlaces.on("crystal_hollows").stream().anyMatch(p -> p.name().contains("Mines of Divan")), "structures move");
        assertTrue(AreaPlaces.on("private_island").isEmpty() && AreaPlaces.on("garden").isEmpty());
        // The Tunnels are a part of the Mines.
        assertEquals(Kind.AREA, place("dwarven_mines", "Glacite Tunnels").kind());
    }

    /** He is in the Hub for one hour a year, so the maps the other places come from do not know him. */
    @Test
    void eventsAreFoundByTheirName() {
        run("new year");
        assertEquals("New Year Celebration", target());
        // The new Hub moved him; the graphs still call her Scolt (tools/world/build_areas.py).
        assertTrue(place("hub", "Baker").points().toString().contains("-37"), place("hub", "Baker").points().toString());
        place("hub", "Feast Baker Scott");
        assertEquals(place("hub", "Baker").points(), place("hub", "New Year Celebration").points());
        assertFalse(run("near").contains("~"), "there is a way to him: " + run("near"));
        run("spooky");
        assertEquals("Spooky Festival", target());
        assertEquals(place("hub", "Fear Mongerer").points(), place("hub", "Spooky Festival").points());
        run("zoo");
        assertEquals("Traveling Zoo", target());
    }

    @Test
    void leadsFromTheFirstDayOnThreeIslands() {
        run("forest");
        assertEquals("Forest", target());
        assertTrue(run("near").startsWith("To Forest · "), run("near"));
        // A known way has a real length, everything else a ~.
        assertFalse(run("near").contains("~"), run("near"));
        arrive("mining_3", "Dwarven Village", at("dwarven_mines", "Dwarven Village", 0));
        assertEquals("", target());
        run("royal mines");
        assertEquals("Royal Mines", target());
        arrive("combat_3", "The End", at("the_end", "Pearl Dealer", 0));
        run("dragon's");
        assertEquals("Dragon's Nest", target());
        assertEquals("", run("off"));
        assertEquals("No line to end. Pick a place with /sbu area", run("off"));
        assertFalse(settings.get(LEARNED).contains("Dragon"));
    }

    /** One in the Tavern, and since 0.26.1 one at the Combat Settlement (tools/world/build_areas.py). */
    @Test
    void twoBartenders() {
        assertEquals(2, place("hub", "Bartender").points().size());
    }

    /** Every place of the two islands that came last, from where a player lands. */
    @Test
    void knownWaysLeadToThePlacesOfTheSafariAndLotusAtoll() {
        var paths = game.kernel().services().get(WalkedPaths.class);
        for (var island : Map.of("safari", at("safari", "Safari Manager", 0), "lotus_atoll", at("lotus_atoll", "Researcher Betty", 0)).entrySet()) {
            arrive(island.getKey(), "None", island.getValue());
            assertTrue(paths.here(), island.getKey());
            var without = new ArrayList<String>();
            for (Place place : AreaPlaces.on(island.getKey())) for (Point point : place.points())
                if (point.distance(feet) > 3 && !new AreaReach(paths).to(feet, point).walked()) without.add(place.name() + " " + point.x() + " " + point.y() + " " + point.z());
            // He stands on a floating island that Researcher Kay throws the player up to. Such a throw is not a step of our ways.
            assertEquals(island.getKey().equals("safari") ? List.of() : List.of("Researcher Tay 26 141 -62"), without);
        }
    }

    @Test
    void leadsOnTheSafari() {
        assertEquals("Hunter Tobias is on another island · /warp safari", run("hunter tobias"));
        arrive("safari", "Critter Safari", at("safari", "Safari Manager", 0));
        assertEquals("Hunter Tobias", target());
        assertTrue(run("near").matches("To Hunter Tobias · \\d+ m · .*"), run("near"));
        feet = at("safari", "Hunter Tobias", 0);
        game.ticks(20);
        assertEquals("", target());
        assertTrue(lines.isEmpty());

        // The sidebar may name the biomes or not: both end the line, and neither makes an entrance a wrong one.
        run("forest");
        assertEquals("Forest Biome", target());
        area("Forest Biome");
        assertEquals("", target());
        assertEquals(List.of("Arrived · Forest Biome"), lines);
        area("Critter Safari");
        run("icy");
        assertEquals("Icy Biome", target());
        var door = game.services().waypoints().on("safari").getFirst();
        feet = new Vec3(door.x() + .5, door.y(), door.z() + .5);
        game.ticks(1);
        assertEquals("", target());
        for (int i = 0; i < 40; i++) tick(1000);
        assertFalse(settings.get(LEARNED).contains("Icy Biome"), settings.get(LEARNED));

        run("safari bell");
        assertEquals("Safari Bells", target());
        run("off");
        for (String no : List.of("ritual", "luigi", "spawn", "gem podiums", "dennis"))
            assertFalse(AreaPlaces.on("safari").stream().anyMatch(p -> p.folded().contains(no)), no);
    }

    @Test
    void leadsOnLotusAtoll() {
        arrive("lotus_atoll", "Lotus Atoll", at("lotus_atoll", "Researcher Betty", 0));
        run("researcher kay");
        assertEquals("Researcher Kay", target());
        feet = at("lotus_atoll", "Researcher Kay", 0);
        game.ticks(20);
        assertEquals("", target());
        run("lotus highlands");
        assertEquals("Lotus Highlands", target());
        feet = at("lotus_atoll", "Researcher Tay", 0);
        area("Lotus Highlands");
        assertEquals("", target());
        assertEquals("You are in Lotus Highlands", run("highlands"));
        run("tewtil");
        assertEquals("Tewtil Tunnel", target());
        // A warp ends it, and it does not come back by itself.
        arrive("lotus_atoll", "Lotus Atoll", at("lotus_atoll", "Researcher Betty", 0));
        assertEquals("", target());
        assertEquals(List.of("Arrived · Lotus Highlands"), lines);
    }

    @Test
    void nothingIsLouderBeforeACommand() {
        for (String mode : List.of("hub", "safari", "lotus_atoll")) {
            if (!mode.equals("hub")) arrive(mode, "Somewhere", new Vec3(.5, 72, .5));
            int alerts = game.alerts().size();
            for (int i = 0; i < 30; i++) {
                feet = feet.add(3, 0, 0);
                tick(1000);
            }
            assertEquals(alerts, game.alerts().size());
            assertTrue(lines.isEmpty());
            assertEquals(1L, values.get(KNOWN).orElseThrow());
            assertTrue(values.get(NEAREST).isEmpty());
            assertTrue(game.services().waypoints().on(mode).isEmpty());
        }
    }

    @Test
    void anNpcIsReachedByDistanceAndQuietly() {
        run("jacob");
        assertEquals("Jacob", target());
        feet = at("hub", "Jacob", 0);
        game.ticks(20);
        assertEquals("", target());
        assertTrue(lines.isEmpty());
        for (int i = 0; i < 5; i++) tick(1000);
        // The sidebar never says Jacob, and that proves nothing.
        assertFalse(settings.get(LEARNED).contains("Jacob"));
        feet = feet.add(30, 0, 0);
        run("jacob");
        assertEquals("Jacob", target());
        run("off");
    }

    @Test
    void aHouseEndsAtItsDoorAndIsKept() {
        run("hexatorum");
        feet = at("hub", "Hexatorum", 0);
        game.ticks(1);
        assertEquals(List.of("Arrived · Hexatorum"), lines);
        for (int i = 0; i < 40; i++) tick(1000);
        assertFalse(settings.get(LEARNED).contains("Hexatorum"));
    }

    @Test
    void exactThenPrefixThenPart() {
        assertEquals("", run("farm"));
        assertEquals("Farm", target());
        run("off");
        // Areas before NPCs with the same beginning, NPCs before places.
        run("wizard");
        assertEquals("Wizard", target());
        run("wizard t");
        assertEquals("Wizard Tower", target());
        run("exatoru");
        assertEquals("Hexatorum", target());
        run("off");
        assertTrue(error("merchant").startsWith("Which one? "));
        assertEquals("No place called \"qqq\". Type /sbu area to search the list", error("qqq"));
    }

    @Test
    void anAreaAndAnNpcOfOneName() {
        assertEquals("This is the area. For the NPC: /sbu area Blacksmith (npc)", run("blacksmith"));
        var area = game.services().waypoints().on("hub").getFirst();
        assertEquals(place("hub", "Blacksmith", Kind.INSIDE).points().getFirst().x(), area.x());
        assertEquals("", run("blacksmith (npc)"));
        var npc = game.services().waypoints().on("hub").getFirst();
        assertEquals(place("hub", "Blacksmith", Kind.NPC).points().getFirst().x(), npc.x());
        run("off");
        assertEquals(List.of("area Blacksmith", "area Blacksmith (npc)"), game.services().modCommands().suggest("area blacksmith"));
    }

    @Test
    void oneNameOnSeveralIslands() {
        run("bank");
        assertEquals("Bank", target());
        assertEquals(place("hub", "Bank").points().getFirst().x(), game.services().waypoints().on("hub").getFirst().x());
        assertEquals("Bank (Gold Mine) is on another island · /warp golem", run("bank (Gold Mine)"));
        arrive("combat_3", "The End", at("the_end", "Pearl Dealer", 0));
        assertEquals("Which one? Bank (Hub), Bank (Gold Mine), Bank (Deep Caverns)", error("bank"));
        assertEquals("Bank (Hub) is on another island · /warp hub", run("bank (Hub)"));
        // A name with brackets of its own.
        assertEquals("Bank (Mage) is on another island · /warp isle", run("bank (mage)"));
    }

    @Test
    void elsewhereSuggestsAWarpAndStartsOnLanding() {
        assertEquals("Vanessa is on another island · /warp park", run("vanessa"));
        assertEquals("", target());
        arrive("foraging_1", "Birch Park", at("the_park", "Birch Park", 0));
        assertEquals("Vanessa", target());
        // A warp ends the line, and it does not come back by itself.
        arrive("hub", "Village", at("hub", "Village", 0));
        assertEquals("", target());

        arrive("foraging_1", "Birch Park", at("the_park", "Birch Park", 0));
        assertEquals("Wizard Tower (Hub) is on another island · /warp wizard_tower", run("wizard tower (Hub)"));
        settings.set(WarpSuggest.LEARNED, "wizard_tower LOCKED");
        assertEquals("Wizard Tower (Hub) is on another island · /warp hub", run("wizard tower (Hub)"));
        assertEquals("Wizard Tower (Hub) is on another island · /warp hub", run("wizard tower (hub)"));
        settings.set(WarpSuggest.LEARNED, "wizard_tower LOCKED;hub LOCKED;museum -40 70 -80 1;castle -250 130 45 1");
        assertEquals("Trade Center is on another island · /warp stonks", run("trade center"));
        // The player's own landing, though another could be closer: that one comes with the mod and may be locked.
        assertEquals("Forest is on another island · /warp " + nearer("Forest"), run("forest"));
        assertEquals("Alda is on another island · /warp taylor", run("alda"));
        // A warp of the same name as the place.
        assertEquals("Torrhus Springs is on another island · /warp springs", run("torrhus springs"));
    }

    private static String nearer(String name) {
        var points = place("hub", name).points();
        return far(points, new Vec3(-39.5, 70.5, -79.5)) < far(points, new Vec3(-249.5, 130.5, 45.5)) ? "museum" : "castle";
    }

    private static double far(List<Point> points, Vec3 from) {
        return points.stream().mapToDouble(p -> p.distance(from)).min().orElseThrow();
    }

    @Test
    void ownPointsWinOverBundledOnes() {
        settings.set(LEARNED, "hub|Forest|e -200 74 -20 Village|");
        run("forest");
        assertEquals(-200, game.services().waypoints().on("hub").getFirst().x());
        // No bundled entrance on the way takes over.
        feet = at("hub", "Forest", 5);
        feet = feet.add(6, 0, 0);
        tick(1000);
        assertEquals(-200, game.services().waypoints().on("hub").getFirst().x());
        assertEquals("Forgot Forest", run("forget forest"));
        assertEquals("", target());
        run("forest");
        assertNotEquals(-200, game.services().waypoints().on("hub").getFirst().x());
        assertEquals("Forest comes with the mod, nothing of yours to forget", run("forget forest"));
        assertEquals("Forest", target());
        assertEquals("Nothing to forget: you have not been to \"jacob\"", error("forget jacob"));
    }

    @Test
    void aWrongEntranceIsSetAsideForThisPlayer() {
        var points = place("hub", "Combat Settlement").points();
        assertEquals(1, points.size());
        run("combat settlement");
        feet = at("hub", "Combat Settlement", 0);
        game.ticks(1);
        assertEquals("", target());
        tick(3000);
        assertEquals("Every known entrance of Combat Settlement was wrong. Try again: /sbu area forget Combat Settlement",
                error("combat settlement"));
        for (int i = 0; i < 31; i++) tick(1000);
        String saved = settings.get(LEARNED);
        assertTrue(saved.contains("hub|Combat Settlement|e " + points.getFirst().x()), saved);
        assertEquals(saved, AreaAtlas.decode(saved).encode());
        arrive("hub", "Village", at("hub", "Village", 0));
        assertTrue(error("combat settlement").startsWith("Every known entrance"));
        assertEquals("All entrances of Combat Settlement count again", run("forget combat settlement"));
        run("combat settlement");
        assertEquals("Combat Settlement", target());
        assertEquals(1, place("hub", "Combat Settlement").points().size());
    }

    @Test
    void entryFromAnySideEndsTheLineAndTeachesIt() {
        run("graveyard");
        feet = feet.add(20, 0, 0);
        tick(1000);
        area("Graveyard");
        assertEquals(List.of("Arrived · Graveyard"), lines);
        assertEquals("", target());
        assertEquals("You are in Graveyard", run("graveyard"));
        for (int i = 0; i < 31; i++) tick(1000);
        assertTrue(settings.get(LEARNED).contains("hub|Graveyard|e " + (int) Math.floor(feet.x())), settings.get(LEARNED));
    }

    @Test
    void quietlySwitchesToTheEntranceThatIsCloserOnFoot() {
        run("mountain");
        int first = game.services().waypoints().on("hub").getFirst().x(), alerts = game.alerts().size();
        for (Point door : place("hub", "Mountain").points()) {
            if (door.x() == first) continue;
            feet = new Vec3(door.x() + 4.5, door.y(), door.z() + .5);
            tick(1000);
            assertEquals("Mountain", target());
        }
        assertNotEquals(first, game.services().waypoints().on("hub").getFirst().x());
        assertEquals(alerts, game.alerts().size());
    }

    /** Walking into another entrance than the one the line leads to is an arrival, not the end of the line without a word. */
    @Test
    void anotherEntranceIsAnArrivalToo() {
        run("mountain");
        int first = game.services().waypoints().on("hub").getFirst().x();
        var doors = place("hub", "Mountain").points();
        int other = doors.getFirst().x() == first ? 1 : 0;
        feet = at("hub", "Mountain", other);
        tick(1000);
        assertEquals(List.of("Arrived · Mountain"), lines);
        assertEquals("", target());
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        // The sidebar says otherwise: this entrance was wrong, not the one the line led to.
        for (int i = 0; i < 34; i++) tick(1000);
        String saved = settings.get(LEARNED);
        assertTrue(saved.contains("hub|Mountain|e " + doors.get(other).x() + " "), saved);
        assertFalse(saved.contains("e " + first + " "), saved);
    }

    /** The line can end sixteen blocks early. Stopping there says nothing about the entrance. */
    @Test
    void aWideArrivalDoesNotJudgeTheEntrance() {
        settings.set(GuideLine.RADIUS, 16L);
        settings.set(LEARNED, "hub|Forest|e -200 74 -20 Village|");
        Vec3 village = feet;
        run("forest");
        feet = new Vec3(-187, 74.5, -19.5);
        game.ticks(20);
        assertEquals("", target());
        for (int i = 0; i < 40; i++) tick(1000);
        assertTrue(settings.get(LEARNED).contains("hub|Forest|e -200 74 -20 Village|"), settings.get(LEARNED));
        // Walking on to it does.
        feet = village;
        run("forest");
        feet = new Vec3(-187, 74.5, -19.5);
        game.ticks(20);
        feet = new Vec3(-199.5, 74, -19.5);
        for (int i = 0; i < 40; i++) tick(1000);
        assertFalse(settings.get(LEARNED).contains("hub|Forest|e -200"), settings.get(LEARNED));
    }

    /** The message about wrong entrances names the area to forget: a longer name of the player's own stays. */
    @Test
    void anExactNameIsThatPlaceAndNoLongerOne() {
        var doors = new ArrayList<String>();
        for (Point p : place("hub", "Farm").points()) doors.add(p.encode());
        settings.set(LEARNED, "hub|Farmhouse|e 20 70 -80 Village|\nhub|Farm|" + String.join(";", doors));
        assertEquals("Every known entrance of Farm was wrong. Try again: /sbu area forget Farm", error("farm"));
        assertEquals("", target());
        assertEquals("All entrances of Farm count again", run("forget farm"));
        assertEquals("Farm comes with the mod, nothing of yours to forget", run("forget farm"));
        run("farm");
        assertEquals("Farm", target());
        run("farmhouse");
        assertEquals("Farmhouse", target());
        assertEquals("Forgot Farmhouse", run("forget farmh"));
    }

    @Test
    void withoutKnownWaysTheStraightLineCounts() {
        settings.set(Setting.toggle("world.walked_paths.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(run("near").matches("[^~]+ ~\\d+ m .*"), run("near"));
        run("jacob");
        assertEquals("Jacob", target());
        assertTrue(run("near").matches("To Jacob · ~\\d+ m · .*"), run("near"));
    }

    @Test
    void ownIslandAndGardenKnowNothing() {
        for (String mode : List.of("dynamic", "garden")) {
            arrive(mode, "None", new Vec3(0, 70, 0));
            assertEquals("No areas known here yet. Walk through them once.", run("near"));
            assertEquals(List.of("area off", "area forget "), game.services().modCommands().suggest("area "));
            assertEquals("Jacob is on another island · /warp taylor", run("jacob"));
        }
    }

    @Test
    void theAlphaNetworkHasOwnPlacesOnly() {
        game.accept(new Facts.HypixelHello("ALPHA"));
        assertEquals("No place called \"jacob\". Type /sbu area to search the list", error("jacob"));
    }

    @Test
    void suggestionsStayShort() {
        var none = game.services().modCommands().suggest("area ");
        assertTrue(none.size() <= 8, none.toString());
        assertEquals("area Village", none.getFirst());
        var some = game.services().modCommands().suggest("area ja");
        assertTrue(some.contains("area Jacob"), some.toString());
        assertTrue(some.stream().allMatch(line -> line.startsWith("area Ja")), some.toString());
    }

    @Test
    void anotherLineTakesOver() {
        run("jacob");
        game.services().triggers().fire(GuideLine.COMMAND, Map.of("text", "50 60 0 Test"));
        assertEquals("", target());
        feet = new Vec3(50.5, 60.5, .5);
        game.ticks(1);
        assertEquals(List.of("Arrived · Test"), lines);
    }
}
