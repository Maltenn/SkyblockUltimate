package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoardSolver.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoardTest.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaterBoardSolverTest {
    private ReplayHarness game;
    private Values values;
    private long now;
    private WaterBoardSolver solver;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.water_board")))
                .map(f -> new FeatureDescriptor(f.id(), f.scope(), f.rating(), f.enabledByDefault(),
                        () -> solver = (WaterBoardSolver) f.factory().get(), f.settings())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    private void open() {
        game.accept(tab("10", 2, 1, 0, "Water Board: [✦]"));
        game.ticks(5);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertEquals(Set.of(WaterFrame.LEVER), game.session().mobs().watchedBlocks());
    }

    private List<Map<String, Object>> listen(String suffix) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.water_board_" + suffix), events::add);
        return events;
    }

    private void scan(int x, boolean read) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i <= 6; i++) {
            var p = FRAME.lever(i);
            rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:lever", p.x(), p.y(), p.z(), 0, 0));
        }
        if (read) {
            rows.add(AreaFact.encode(grid(true, false)));
            rows.add(AreaFact.encode(doors()));
        }
        game.accept(new Facts.Entities("Me", x, 61, 11, rows));
        game.ticks(20);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void ready() {
        open();
        assertFalse(game.session().patterns().contains(WaterPatterns.PUZZLE.key()));
        assertTrue(WaterPatterns.PUZZLE.compiled().matcher("Water Board").matches());
        scan(30, false);
        assertEquals(2, game.session().mobs().areaRequests().size());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        scan(15, false);
        assertEquals("reading", values.get(STATE).orElseThrow());
        assertTrue(values.get(STEPS_LEFT).isEmpty());
        scan(15, true);
        assertEquals("ready", values.get(STATE).orElseThrow());
        assertEquals("Gold", values.get(NEXT).orElseThrow());
        assertEquals("blue", values.get(GATES).orElseThrow());
        assertTrue(values.get(NEXT_IN).isEmpty());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(Shape.Label.class::isInstance));
    }

    @Test void cardWaitsForTheFirstStep() {
        open();
        scan(15, false);
        assertEquals("reading", values.get(STATE).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        scan(15, true);
        assertTrue(values.get(CARD).orElseThrow().step().startsWith("Step 1/2"));
    }

    @Test void identicalScansReusePreviewAndLabels() {
        ready();
        var shapes = List.copyOf(game.services().worldShapes().shapes());
        for (int i = 0; i < 5; i++) scan(15, true);
        assertEquals(1, solver.previewSimulations());
        var after = List.copyOf(game.services().worldShapes().shapes());
        assertEquals(shapes.size(), after.size());
        for (int i = 0; i < shapes.size(); i++) assertSame(shapes.get(i), after.get(i));
    }

    @Test void noPlanShowsOnlyAnAimedOutcome() {
        int[] aim = {-1};
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<TargetBlock> aimed(double raise, int reach) {
                return aim[0] < 0 ? Optional.empty()
                        : Optional.of(new TargetBlock(WaterFrame.LEVER, FRAME.lever(aim[0])));
            }
        });
        open();
        scan(15, false);
        var ids = new ArrayList<>(doors().ids());
        ids.set(3, "minecraft:stone"); // A closed gate the straight shaft cannot reach.
        var observation = new Facts.Entities("Me", 15, 61, 11, List.of(AreaFact.encode(grid(true, false)),
                AreaFact.encode(new BlockArea(doors().min(), 1, 2, 5, ids))));
        game.accept(observation);
        game.ticks(40);
        assertEquals("no_plan", values.get(STATE).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        aim[0] = 1;
        game.accept(observation);
        assertEquals(new Card("", "", "", "Gold reaches 1 outlet"), values.get(CARD).orElseThrow());
        assertEquals(2, solver.previewSimulations());
        aim[0] = -1;
        game.accept(observation);
        assertEquals(2, solver.previewSimulations());
        assertTrue(values.get(CARD).isEmpty());
    }

    private void running() {
        ready();
        game.kernel().events().post(new BlockUsed(WaterFrame.LEVER, FRAME.lever(1), 0));
        assertEquals(2L, values.get(STEPS_LEFT).orElseThrow());
        game.kernel().events().post(new BlockChanged("minecraft:gold_block", AIR, FRAME.at(15,77,26), 0));
        assertEquals("Water", values.get(NEXT).orElseThrow());
        game.kernel().events().post(new BlockChanged(AIR, "minecraft:water", FRAME.at(15,78,26), 0));
        assertEquals("running", values.get(STATE).orElseThrow());
        assertTrue(values.get(FINISH).orElseThrow() > 0);
        assertTrue(values.get(NEXT).isEmpty());
    }

    @Test void serverMovesAndRecovery() {
        var done = listen("done");
        var changes = listen("replanned");
        var flips = listen("flip");
        running();
        assertEquals(2, flips.size());
        game.kernel().events().post(new BlockChanged(AIR, "minecraft:gold_block", FRAME.at(15,77,26), 0));
        game.kernel().events().post(new BlockChanged("minecraft:gold_block", AIR, FRAME.at(15,77,27), 0));
        game.ticks(20);
        assertEquals(List.of(Map.of("reason","lever")), changes);
        assertEquals("replanned", values.get(STATE).orElseThrow());
        // Time to notice the new plan and to reach the lever.
        assertEquals(0.9, values.get(NEXT_IN).orElseThrow());
        game.accept(tab("10", 2, 1, 0, "Water Board: [✔]"));
        game.ticks(10);
        assertEquals(1, done.size());
        assertEquals("done", values.get(STATE).orElseThrow());
        stopped();
    }

    @Test void islandExitDoesNotFinish() {
        var done = listen("done");
        running();
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "hub", null));
        game.ticks(5);
        assertTrue(done.isEmpty());
        assertTrue(values.get(STATE).isEmpty());
        stopped();
    }

    @Test void wrongIdentityRequiresMovement() {
        var changes = listen("replanned");
        ready();
        game.kernel().events().post(new BlockUsed(WaterFrame.LEVER, FRAME.lever(4), 0));
        assertTrue(changes.isEmpty());
        game.kernel().events().post(new BlockChanged("minecraft:gold_block", AIR, FRAME.at(15,77,26), 500));
        game.ticks(10);
        assertEquals(List.of(Map.of("reason","identity")), changes);
        assertEquals("Levers checked again", values.get(CARD).orElseThrow().hint());
    }

    /** Water has just entered a board where the next lever waits until it reaches the fork in this row. */
    private void observedEntrance(int fork) {
        open();
        scan(15, false);
        game.kernel().events().post(new BlockChanged(AIR, "minecraft:water", FRAME.at(15,78,26), 0));
        var ids = new ArrayList<>(Collections.nCopies(912, "minecraft:stone"));
        for (int i : new int[]{1,6,9,12,17}) ids.set(i, AIR);
        for (int i = 0; i <= fork; i++) {
            ids.set(i * 19 + 6, AIR);
            ids.set(i * 19 + 12, AIR);
        }
        for (int i = 6; i <= 12; i++) ids.set(fork * 19 + i, AIR);
        for (int i = fork + 1; i <= 19; i++) ids.set(i * 19 + 9, AIR);
        ids.set(WaterBoard.ENTRY, "minecraft:water");
        ids.set(20, "minecraft:water");
        ids.set(1, "minecraft:coal_block");
        ids.set(fork * 19 + 10, "minecraft:coal_block");
        var gateIds = new ArrayList<>(Collections.nCopies(10, AIR));
        gateIds.set(3, "minecraft:stone");
        gateIds.set(7, "minecraft:stone");
        var grid = new BlockArea(FRAME.cell(0,0), 19,24,2,ids);
        var gates = new BlockArea(doors().min(), 1,2,5,gateIds);
        game.accept(new Facts.Entities("Me",15,61,11,List.of(AreaFact.encode(grid), AreaFact.encode(gates))));
        game.ticks(20);
        assertEquals("running", values.get(STATE).orElseThrow());
    }

    @Test void timedRecoveryCountsDownFromObservedEntrance() {
        var due = listen("flip");
        observedEntrance(18);
        double wait = values.get(NEXT_IN).orElseThrow();
        assertTrue(wait > 0);
        assertTrue(due.isEmpty());
        now = Math.round(wait * 1000);
        game.ticks(5);
        assertEquals(0.0, values.get(NEXT_IN).orElseThrow());
        assertEquals(1, due.size());
    }

    @Test void previewAndWaterDeviation() {
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<TargetBlock> aimed(double raise, int reach) {
                return Optional.of(new TargetBlock(WaterFrame.LEVER, FRAME.lever(1)));
            }
        });
        ready();
        // The current path is blocked immediately. Only the aimed preview reaches the shaft.
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(Shape.Line.class::isInstance));
        game.kernel().events().post(new BlockChanged("minecraft:gold_block", AIR, FRAME.at(15,77,26), 0));
        game.kernel().events().post(new BlockChanged(AIR, "minecraft:water", FRAME.at(15,78,26), 0));
        var changes = listen("replanned");
        var area = grid(false, true);
        var ids = new ArrayList<>(area.ids());
        for (int i = 1; i <= 3; i++) ids.set(WaterBoard.ENTRY - i * 19, "minecraft:water");
        var shifted = new BlockArea(area.min(),19,24,2,ids);
        var observation = new Facts.Entities("Me",15,61,11,List.of(AreaFact.encode(shifted),AreaFact.encode(doors())));
        game.accept(observation);
        game.ticks(10);
        game.accept(observation);
        assertEquals(List.of(Map.of("reason", "water")), changes);
        game.accept(tab("10", 2, 1, 0, "Water Board: [✖]"));
        game.ticks(5);
        stopped();
    }

    private void stopped() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
    }

    @Test void theReplannedHintEndsWhileWaterRuns() {
        observedEntrance(6);
        double before = values.get(NEXT_IN).orElseThrow();
        assertTrue(before > 2.2, "wait " + before);
        // The coal lever flipped by mistake and flipped back at once.
        var coal = FRAME.at(16, 64, 26);
        game.kernel().events().post(new BlockChanged("minecraft:coal_block", AIR, coal, now));
        game.kernel().events().post(new BlockChanged(AIR, "minecraft:coal_block", coal, now));
        game.ticks(5);
        assertEquals("replanned", values.get(STATE).orElseThrow());
        assertEquals("New plan", values.get(CARD).orElseThrow().hint());
        for (int i = 0; i < 41; i++) {
            now += 50;
            game.ticks(1);
        }
        assertTrue(values.get(NEXT_IN).orElseThrow() < before, "the water still runs");
        assertEquals("running", values.get(STATE).orElseThrow());
        assertEquals("", values.get(CARD).orElseThrow().hint());
    }
}
