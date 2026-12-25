package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.AskedLine;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The way to a quest giver over the ways that come with the mod, for a player who has met none of them. */
class ParkQuestWaysTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final String PEAR = "22222222-2222-2222-2222-222222222222";
    private static final Vec3 HUB = new Vec3(.5, 77, -1.5);
    private static final Vec3 LUMBER_JACK = place("Lumber Jack"), CHARLIE = place("Charlie"), KELLY = place("Kelly"),
            RYAN = place("Ryan"), XAVIER = place("Worker Xavier"), MELODY = place("Melody"), MOLBERT = place("Molbert");

    private ReplayHarness game;
    private WalkedPaths paths;
    private Subscription learning, mapped;
    private Vec3 feet = KELLY;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("foraging.quests"))).toList()));
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        paths = game.kernel().services().get(WalkedPaths.class);
        learning = paths.learn(Id.of("test.paths"));
        mapped = paths.mapped(Id.of("test.paths"));
        warp("foraging_1", KELLY, APPLE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static Vec3 place(String npc) {
        return ParkGivers.BUNDLED.get(npc).feet();
    }

    private void warp(String mode, Vec3 to, String profile) {
        feet = to;
        game.warp("mini1A", mode, profile.equals(APPLE) ? "Apple" : "Pear", profile);
        game.ticks(10);
    }

    private void gate(String quest) {
        game.accept(new Facts.Chat(GameText.of("You must complete the " + quest + " Quest to use this!"), false));
    }

    /** One read of the tags around the player. */
    private void see(Object... namesAndPlaces) {
        var seen = new ArrayList<Facts.SeenEntity>();
        for (int i = 0; i < namesAndPlaces.length; i += 2) {
            var at = (Vec3) namesAndPlaces[i + 1];
            seen.add(new Facts.SeenEntity(i + 1, "name_tag", (String) namesAndPlaces[i], at.x(), at.y(), at.z(), 0, 0));
        }
        game.accept(new Facts.Entities("Self", feet.x(), feet.y(), feet.z(), seen));
    }

    private void look(int reads) {
        for (int i = 0; i < reads; i++) see("Birch Tree", feet.add(3, 1, 0));
    }

    private void menu(String line) {
        game.kernel().events().post(new MenuChanged(Optional.of(new Menu("unknown", "Quest Log", Optional.empty(), 54,
                List.of(BeaconBoardTest.item(1, "paper", "The Park", false, line)))), Optional.empty()));
    }

    private void objective(String text) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Objective"), GameText.of(text))));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private List<Shape> way() {
        return shapes().stream().filter(s -> s instanceof Shape.Line || s instanceof Shape.Guide).toList();
    }

    private List<String> labels() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }

    private void assertWay(String label) {
        assertEquals(List.of(label), labels());
        var way = way();
        assertTrue(way.size() > 2 && way.size() <= 49, "one way " + way.size());
        assertInstanceOf(Shape.Guide.class, way.getFirst());
        assertTrue(way.stream().noneMatch(s -> s instanceof Shape.Line l && l.throughWalls()
                || s instanceof Shape.Guide g && g.throughWalls()));
        assertTrue(game.services().worldShapes().tagged().stream()
                .anyMatch(group -> "route".equals(group.category()) && group.shapes().equals(way)));
    }

    /** On foot along the line until it ends. Returns where that is. */
    private Vec3 walk() {
        for (int step = 0; step < 400 && way().size() > 1; step++) {
            var way = way();
            var first = ((Shape.Guide) way.getFirst()).to().add(0, -.6, 0);
            var second = ((Shape.Line) way.get(1)).to().add(0, way.size() == 2 ? 0 : -.6, 0);
            feet = feet.distanceTo(first) > 1 ? first : second;
            game.ticks(10);
        }
        assertEquals(List.of(), way(), "it arrives");
        return feet;
    }

    @Test
    void theSevenPlacesComeWithTheirLicence() {
        assertEquals(7, ParkGivers.BUNDLED.size());
        assertNotNull(ParkGivers.class.getResource("/data/foraging/park_givers.LICENSE.txt"));
        for (var quest : ParkQuestChain.ALL) {
            for (String giver : List.of(quest.first(), quest.last())) {
                assertTrue(ParkGivers.find(giver, quest.index() == 1 ? "hub" : "the_park").isPresent(), giver);
            }
        }
        assertTrue(ParkGivers.parse("npc,island,x,y,z,source,note\nRyan,the_park,1,?,3,X,\nRyan,1,2").isEmpty());
    }

    @Test
    void leadsToEveryUnseenGiverOnBothIslands() {
        assertEquals(List.of(), shapes(), "quiet before a gate names a quest");
        for (var stop : List.of(new Object[] {"Into the Woods", "Charlie", CHARLIE},
                new Object[] {"A Helping Hand", "Kelly", KELLY}, new Object[] {"The Campfire Cult", "Ryan", RYAN},
                new Object[] {"The Rebuild", "Worker Xavier", XAVIER}, new Object[] {"Mole Problems", "Molbert", MOLBERT})) {
            gate((String) stop[0]);
            assertWay(stop[1] + " (should be here)");
            assertTrue(walk().distanceTo((Vec3) stop[2]) <= 4, stop[1] + " " + feet);
        }
        warp("hub", HUB, PEAR);
        assertEquals(List.of(), shapes());
        gate("Foraging Tutorial");
        assertWay("Lumber Jack (should be here)");
        assertTrue(walk().distanceTo(LUMBER_JACK) <= 4, "" + feet);
    }

    @Test
    void gateTalkGatherDoneAndTheNextGate() {
        gate("Into the Woods");
        assertWay("Charlie (should be here)");
        feet = CHARLIE.add(12, 0, 0);
        see("Charlie", CHARLIE.add(2, 2, 1));
        assertEquals(List.of("Charlie · Into the Woods"), labels(), "the tag wins over the bundled place");
        feet = CHARLIE;
        see("Charlie", CHARLIE.add(2, 2, 1));
        game.ticks(10);
        assertEquals(List.of(), shapes(), "nothing while they talk");
        feet = KELLY;
        look(1);
        assertWay("Charlie (seen here)");
        assertEquals(1, shapes().stream().filter(Shape.Beam.class::isInstance).count());
        menu("✔ Into the Woods");
        game.ticks(20);
        assertEquals(List.of(), shapes(), "nothing for a finished quest");
        gate("The Campfire Cult");
        assertWay("Ryan (should be here)");
    }

    @Test
    void ownSightingWinsOverTheBundledPlaceAndSurvivesAWarp() {
        gate("Into the Woods");
        var elsewhere = CHARLIE.add(-3, 2, 2);
        feet = CHARLIE.add(5, 0, 0);
        see("Charlie", elsewhere);
        feet = KELLY;
        look(1);
        game.ticks(10);
        assertWay("Charlie (seen here)");
        var way = way();
        warp("hub", HUB, APPLE);
        assertEquals(List.of(), shapes(), "the giver is on the other island");
        warp("foraging_1", KELLY, APPLE);
        assertWay("Charlie (seen here)");
        assertEquals(way, way());
        warp("foraging_1", KELLY, PEAR);
        assertEquals(List.of(), shapes(), "another profile has its own quest");
        gate("Into the Woods");
        assertWay("Charlie (should be here)");
    }

    @Test
    void anEmptyPlaceIsNotInsistedOn() {
        gate("Into the Woods");
        look(30);
        assertWay("Charlie (should be here)");
        feet = CHARLIE;
        game.ticks(100);
        feet = KELLY;
        game.ticks(10);
        assertWay("Charlie (should be here)");
        feet = CHARLIE;
        look(9);
        feet = KELLY;
        look(1);
        assertWay("Charlie (should be here)");
        feet = CHARLIE;
        look(10);
        feet = KELLY;
        look(1);
        game.ticks(20);
        assertEquals(List.of(), shapes());
        warp("foraging_1", KELLY, APPLE);
        assertEquals(List.of(), shapes(), "a warp does not bring it back");
        see("Charlie", CHARLIE.add(1, 2, 0));
        assertWay("Charlie · Into the Woods");
    }

    @Test
    void firstXavierThenMelody() {
        gate("The Rebuild");
        assertWay("Worker Xavier (should be here)");
        see("Melody", MELODY.add(1, 2, 0));
        assertEquals(List.of("Worker Xavier (should be here)", "Melody · The Rebuild"), labels(), "in view, but not her turn");
        look(1);
        assertWay("Worker Xavier (should be here)");
        objective("Talk to Melody");
        assertWay("Melody (seen here)");
        objective("Collect Oak");
        assertWay("Worker Xavier (should be here)");
        feet = XAVIER;
        see("Worker Xavier", XAVIER.add(2, 2, 0));
        assertWay("Melody (seen here)");
        warp("foraging_1", KELLY, APPLE);
        assertWay("Melody (seen here)");
        objective("Talk to Worker Xavier");
        assertWay("Worker Xavier (seen here)");
        warp("foraging_1", KELLY, PEAR);
        gate("The Rebuild");
        assertWay("Worker Xavier (should be here)");
        feet = XAVIER;
        look(10);
        assertWay("Melody (should be here)");
    }

    @Test
    void withoutAWayThePictureIsTheOldOneAndALateWayReachesAPlayerWhoStandsStill() {
        mapped.close();
        gate("Into the Woods");
        game.ticks(20);
        assertEquals(List.of(), shapes(), "an unseen giver stays unknown");
        mapped = paths.mapped(Id.of("test.paths"));
        game.ticks(10);
        assertWay("Charlie (should be here)");
        var way = way();
        game.ticks(40);
        assertEquals(way, way());
        learning.close();
        game.ticks(10);
        assertEquals(List.of(), shapes());
        see("Charlie", CHARLIE.add(1, 2, 0));
        look(1);
        game.ticks(10);
        assertEquals(List.of(Shape.Beam.class, Shape.Label.class), shapes().stream().map(Object::getClass).toList());
        learning = paths.learn(Id.of("test.paths"));
        game.ticks(10);
        assertWay("Charlie (seen here)");
        game.kernel().settings().set(ParkQuests.MARKER, false);
        assertEquals(List.of(), shapes());
        game.kernel().settings().set(ParkQuests.MARKER, true);
        assertWay("Charlie (seen here)");
    }

    /** Another line leads while the quest changes: the new giver is marked by what is known of them, not of the last one. */
    @Test
    void anotherGiverIsSettledAgainWhileALineAskedForLeads() {
        gate("Into the Woods");
        assertWay("Charlie (should be here)");
        var guide = new AskedLine(game);
        guide.set(true);
        mapped.close();
        learning.close();
        gate("A Helping Hand");
        feet = CHARLIE;
        look(1);
        game.ticks(20);
        assertEquals(List.of(), shapes(), "no way to Kelly is known and nobody saw them");
        guide.close();
    }

    @Test
    void aLineAskedForGoesFirst() {
        var asked = new AskedWays(game);
        warp("foraging_1", KELLY, APPLE);
        var values = game.session().values();
        gate("Into the Woods");
        assertWay("Charlie (should be here)");
        var way = way();
        var guide = new AskedLine(game);
        guide.set(false);
        assertEquals(way, way());
        guide.set(true);
        assertEquals(List.of(), way(), "at once");
        assertEquals(List.of("Charlie (should be here)"), labels());
        assertTrue(values.get(ParkQuests.CARD).isPresent());
        int before = asked.count;
        game.ticks(40);
        look(20);
        assertEquals(before, asked.count, "no way that is not drawn");
        assertEquals(List.of("Charlie (should be here)"), labels());
        assertEquals(List.of(), way());
        guide.set(false);
        assertEquals(way, way(), "at once");

        // Met meanwhile, and the next quest meanwhile.
        guide.set(true);
        feet = CHARLIE;
        see("Charlie", CHARLIE.add(2, 2, 1));
        assertEquals(List.of(), shapes(), "there");
        feet = KELLY;
        look(1);
        assertEquals(List.of("Charlie (seen here)"), labels());
        guide.set(false);
        assertWay("Charlie (seen here)");
        guide.set(true);
        gate("The Campfire Cult");
        assertEquals(List.of("Ryan (should be here)"), labels());
        assertEquals(List.of(), way());
        warp("foraging_1", KELLY, APPLE);
        assertEquals(List.of("Ryan (should be here)"), labels(), "a line set before the guide starts leaves its mark");
        assertEquals(List.of(), way());
        before = asked.count;
        game.ticks(40);
        assertEquals(before, asked.count, "known, so not asked again");
        guide.close();
        assertWay("Ryan (should be here)");
    }

    @Test
    void whileWaitingAGiverWithoutAWayStaysUnmarked() {
        mapped.close();
        var guide = new AskedLine(game);
        guide.set(true);
        gate("Into the Woods");
        game.ticks(20);
        assertEquals(List.of(), shapes());
        mapped = paths.mapped(Id.of("test.paths"));
        game.ticks(10);
        assertEquals(List.of("Charlie (should be here)"), labels());
        assertEquals(List.of(), way());
    }
}
