package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.features.dungeons.WaterPlanner.Move;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The four boards of the room with all ten sets of closed doors. */
class WaterPlansTest {
    private static final String AIR = "minecraft:air", STONE = "minecraft:stone_bricks";
    private long now = 1_000_000;
    private ReplayHarness game;
    private Values values;
    private WaterFrame frame;
    private int variant, pulled, closed;
    private boolean on, puddle;

    /** The switches where the sources put them, the rest of the board open. */
    private static List<String> cells(int variant, int pulled) {
        var ids = new ArrayList<>(Collections.nCopies(2 * SIZE, AIR));
        for (int i = 0; i < SIZE; i++) ids.set(i + SIZE, STONE);
        for (int i = 0; i < WIDTH; i++) if (i % 4 != 1) ids.set(i, STONE);
        for (int type = 0; type < 6; type++) {
            int[] at = WaterPlans.FIRST[variant - 1][type];
            if (at == null) continue;
            int cell = ENTRY + at[1] * WIDTH + at[0];
            boolean front = (at[2] == 0) == ((pulled >> type & 1) == 0);
            ids.set(cell, front ? WaterFrame.IDS.get(type) : AIR);
            ids.set(cell + SIZE, front ? AIR : WaterFrame.IDS.get(type));
        }
        return ids;
    }

    private static BlockArea turned(WaterFrame frame, int x, int y, int z, int w, int h, int d, List<String> ids) {
        Vec3 a = frame.at(x, y, z), b = frame.at(x + w - 1, y + h - 1, z + d - 1);
        var min = new Vec3(Math.min(a.x(), b.x()), a.y(), Math.min(a.z(), b.z()));
        int sx = (int) Math.abs(a.x() - b.x()) + 1, sz = (int) Math.abs(a.z() - b.z()) + 1;
        var out = new String[ids.size()];
        for (int i = 0; i < ids.size(); i++) {
            var p = frame.at(x + i % w, y + i / w % h, z + i / w / h).add(-min.x(), -min.y(), -min.z());
            out[(int) (p.x() + sx * (p.y() + h * p.z()))] = ids.get(i);
        }
        return new BlockArea(min, sx, h, sz, List.of(out));
    }

    private static WaterBoard board(WaterFrame frame, int variant, int pulled, int closed) {
        return WaterBoard.read(frame, turned(frame, 6, 58, 26, 19, 24, 2, cells(variant, pulled)),
                doors(frame, closed), new WaterOutlets()).orElseThrow();
    }

    private static BlockArea doors(WaterFrame frame, int closed) {
        var ids = new ArrayList<String>();
        for (int z = 15; z <= 19; z++) {
            for (int y = 0; y < 2; y++) ids.add((closed >> 19 - z & 1) != 0 ? "minecraft:purple_wool" : AIR);
        }
        return turned(frame, 15, 56, 15, 1, 2, 5, ids);
    }

    private static List<Integer> doorSets() {
        var sets = new ArrayList<Integer>();
        for (int i = 0; i < 32; i++) if (Integer.bitCount(i) == 3) sets.add(i);
        return sets;
    }

    @Test
    void everyBoardAndDoorSetHasBothPlansFromAnyLevers() {
        assertEquals(80, WaterPlans.keys().size());
        var random = new Random(7);
        for (var room : RealRooms.frames()) {
            var frame = WaterFrame.of(room);
            assertEquals(RealRooms.at(room, 20, 61, 15), frame.lever(1));
            assertEquals(RealRooms.at(room, 15, 78, 26), frame.cell(ENTRY, 0));
            for (int variant = 1; variant <= 4; variant++) {
                int types = board(frame, variant, 0, 7).types;
                for (int closed : doorSets()) {
                    for (boolean fast : new boolean[]{false, true}) {
                        int pulled = random.nextInt(64) & types;
                        var fresh = WaterPlans.plan(board(frame, variant, 0, closed), fast).orElseThrow();
                        var used = board(frame, variant, pulled, closed);
                        assertEquals(variant, WaterPlans.variant(used));
                        var plan = WaterPlans.plan(used, fast).orElseThrow();
                        assertEquals(before(fresh), before(plan) ^ pulled);
                        assertEquals(after(fresh), after(plan));
                        assertEquals(fast, plan.finish() < 0);
                        if (!fast) assertTrue(plan.finish() > plan.moves().getLast().tick());
                        if (fast) assertEquals(0, before(fresh));
                        for (int i = 1; i < plan.moves().size(); i++) {
                            assertTrue(plan.moves().get(i).tick() >= plan.moves().get(i - 1).tick());
                        }
                        for (var move : plan.moves()) {
                            assertTrue(move.type() == WaterFrame.SOURCE || (types >> move.type() & 1) != 0);
                        }
                    }
                }
            }
        }
    }

    private static int before(WaterPlanner.Plan plan) {
        int mask = 0;
        for (var move : plan.moves()) {
            if (move.type() == WaterFrame.SOURCE) return mask;
            mask ^= 1 << move.type();
        }
        throw new AssertionError("no water");
    }

    private static List<Move> after(WaterPlanner.Plan plan) {
        return plan.moves().subList(plan.moves().indexOf(new Move(WaterFrame.SOURCE, 0)), plan.moves().size());
    }

    @Test
    void anotherBoardAWetOneOrTwoDoorsHaveNone() {
        var frame = WaterFrame.of(RealRooms.frames().getFirst());
        var wet = board(frame, 2, 0, 7);
        wet.wet.set(40);
        assertTrue(WaterPlans.plan(wet, false).isEmpty());
        assertTrue(WaterPlans.known(wet));
        assertTrue(WaterPlans.plan(board(frame, 2, 0, 3), false).isEmpty());
        var other = board(frame, 2, 0, 7);
        other.cells[ENTRY - 2 * WIDTH + 3] = OPEN;
        assertEquals(0, WaterPlans.variant(other));
    }

    @Test
    void aSwitchBlockCanBeOutWhileItsKindIsIn() {
        var frame = WaterFrame.of(RealRooms.frames().getFirst());
        var ids = cells(1, 0);
        ids.set(5 * WIDTH + SIZE, WaterFrame.IDS.get(0));
        var board = WaterBoard.read(frame, turned(frame, 6, 58, 26, 19, 24, 2, ids), doors(frame, 7),
                new WaterOutlets()).orElseThrow();
        int coal = ENTRY - 2 * WIDTH;
        assertFalse(board.front(5 * WIDTH));
        assertTrue(board.front(coal));
        board.extended ^= 1;
        assertTrue(board.front(5 * WIDTH));
        assertFalse(board.front(coal));
    }

    private void enter(Path folder, RoomFrame room, boolean fast) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), RealRooms.withoutDetection());
        values = game.kernel().services().get(Values.class);
        game.kernel().services().get(Settings.class).set(WaterBoardSolver.PLAN, fast ? "fast" : "steady");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        game.accept(tab("10", 2, 1, 0, "Water Board: [✦]"));
        game.ticks(5);
        var info = game.kernel().services().get(Values.class).publish(DungeonRooms.INFO);
        info.set(RealRooms.info("Water Board", room));
        frame = WaterFrame.of(room);
        on = puddle = false;
        look();
        look();
    }

    private void look() {
        var ids = cells(variant, pulled);
        if (on) ids.set(ENTRY, "minecraft:water");
        if (puddle) ids.set(1, "minecraft:water");
        var player = frame.at(15, 61, 11);
        game.accept(new Facts.Entities("Me", player.x(), player.y(), player.z(), List.of(
                AreaFact.encode(turned(frame, 6, 58, 26, 19, 24, 2, ids)), AreaFact.encode(doors(frame, closed)))));
        game.ticks(2);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void pull(int type) {
        var bus = game.kernel().events();
        bus.post(new BlockUsed(WaterFrame.LEVER, frame.lever(type), now));
        now += 150;
        if (type == WaterFrame.SOURCE) {
            on = !on;
            bus.post(new BlockChanged(on ? AIR : "minecraft:water", on ? "minecraft:water" : AIR,
                    frame.cell(ENTRY, 0), now));
            return;
        }
        int[] at = WaterPlans.FIRST[variant - 1][type];
        int cell = ENTRY + at[1] * WIDTH + at[0];
        boolean front = (at[2] == 0) == ((pulled >> type & 1) == 0);
        pulled ^= 1 << type;
        String id = WaterFrame.IDS.get(type);
        bus.post(new BlockChanged(front ? id : AIR, front ? AIR : id, frame.cell(cell, 0), now));
        bus.post(new BlockChanged(front ? AIR : id, front ? id : AIR, frame.cell(cell, 1), now));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private String state() {
        return values.get(WaterBoardSolver.STATE).orElse("");
    }

    @Test
    void theCardLeadsThroughEveryPlan(@TempDir Path folder) {
        var random = new Random(3);
        int run = 0;
        for (var room : RealRooms.frames()) {
            for (boolean fast : new boolean[]{false, true}) {
                for (int closedSet : doorSets()) {
                    variant = 1 + run % 4;
                    pulled = random.nextInt(64);
                    closed = closedSet;
                    enter(folder.resolve("run" + run++), room, fast);
                    var expected = WaterPlans.plan(board(frame, variant, pulled, closed), fast).orElseThrow();
                    assertEquals("ready", state());
                    assertEquals(expected.finish() < 0, values.get(WaterBoardSolver.FINISH).isEmpty());
                    long start = 0;
                    for (var move : expected.moves()) {
                        assertEquals(WaterFrame.NAMES.get(move.type()), values.get(WaterBoardSolver.NEXT).orElseThrow(),
                                run + " " + expected);
                        if (start > 0) {
                            // A person: up to a third of a second beside the time.
                            now = Math.max(now, start + move.tick() * 50L + random.nextInt(-300, 300));
                            game.ticks(1);
                        } else if (move.type() == WaterFrame.SOURCE) start = now;
                        pull(move.type());
                        look();
                        assertEquals("running", start > 0 ? state() : "running", run + " " + move + " " + expected);
                    }
                    assertEquals(0L, values.get(WaterBoardSolver.STEPS_LEFT).orElseThrow());
                    closed = 0;
                    look();
                    assertEquals("open", state());
                    assertTrue(values.get(WaterBoardSolver.CARD).isEmpty());
                    game.accept(tab("10", 2, 1, 0, "Water Board: [✔]"));
                    game.ticks(5);
                    assertEquals("done", state());
                }
            }
        }
    }

    @Test
    void leversBeforeTheWaterGoInAnyOrderAndAWrongOneGoesBack(@TempDir Path folder) {
        variant = 1;
        closed = 7; // Gold, Quartz, Diamond and Terracotta before the water
        enter(folder, RealRooms.frames().get(1), false);
        assertEquals("Gold", values.get(WaterBoardSolver.NEXT).orElseThrow());
        pull(5);
        assertEquals("Gold", values.get(WaterBoardSolver.NEXT).orElseThrow());
        assertEquals("ready", state());
        assertEquals(6L, values.get(WaterBoardSolver.STEPS_LEFT).orElseThrow());
        pull(0);
        assertEquals("Coal", values.get(WaterBoardSolver.NEXT).orElseThrow());
        assertEquals("replanned", state());
        assertEquals(7L, values.get(WaterBoardSolver.STEPS_LEFT).orElseThrow());
    }

    @Test
    void waterLeftInTheBoardWaitsAndADeadEndStartsAgain(@TempDir Path folder) {
        variant = 3;
        closed = 7;
        enter(folder, RealRooms.frames().get(2), false);
        pull(WaterFrame.SOURCE);
        // Without its levers this plan is over. The open shafts of this test board lead the water nowhere useful.
        now += 60_000;
        game.ticks(300);
        look();
        game.ticks(300);
        assertEquals("restart", state());
        assertEquals("Water", values.get(WaterBoardSolver.NEXT).orElseThrow());
        puddle = true;
        pull(WaterFrame.SOURCE);
        look();
        assertEquals("draining", state());
        assertEquals("Wait until the water is gone", values.get(WaterBoardSolver.CARD).orElseThrow().hint());
        puddle = false;
        look();
        assertEquals("ready", state());
        assertEquals("Gold", values.get(WaterBoardSolver.NEXT).orElseThrow());
    }
}
