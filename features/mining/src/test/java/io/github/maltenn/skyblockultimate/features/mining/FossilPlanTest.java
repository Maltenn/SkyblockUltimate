package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.mining.FossilPlan.State;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

class FossilPlanTest {
    private static final long FULL = (1L << FossilShapes.TILES) - 1;
    private final FossilPlan solver = new FossilPlan();

    private static FossilBoard board(long found, long empty, int charges, double percent) {
        return new FossilBoard(found, empty, charges, percent, 0.1);
    }

    private static FossilShapes.Fossil fossil(String name) {
        return FossilShapes.ALL.stream().filter(f -> f.name().equals(name)).findFirst().orElseThrow();
    }

    /** The board as the menu would show it with this fossil in the ground. */
    private static FossilBoard seen(FossilShapes.Fossil fossil, long place, long dug, int charges) {
        long found = place & dug;
        return board(found, dug & ~place, charges, Math.floor(1000.0 * Long.bitCount(found) / fossil.tiles()) / 10);
    }

    private FossilPlan.Plan solve(FossilBoard board) {
        return solver.solve(board, solver.narrow(board, solver.allKinds()), -1);
    }

    @Test
    void shapesAndTurns() {
        assertEquals(List.of("Tusk 8 40", "Webbed 10 18", "Clubbed 11 24", "Spine 12 46", "Footprint 13 40", "Ugly 16 36"),
                FossilShapes.ALL.stream().map(f -> f.name() + " " + f.tiles() + " " + f.places().length).toList());
        assertEquals("##/#./#.", text(FossilShapes.turn(FossilShapes.shape("#../###"), "R90")));
        var corner = FossilShapes.shape("##./#../#..");
        assertEquals("###/..#/...", text(FossilShapes.turn(corner, "R90")));
        assertEquals("..#/..#/.##", text(FossilShapes.turn(corner, "R180")));
        assertEquals(".../#../###", text(FossilShapes.turn(corner, "R270")));
        assertEquals("#../#../##.", text(FossilShapes.turn(corner, "F-R0")));
        assertEquals("###/#../...", text(FossilShapes.turn(corner, "F-R90")));
    }

    private static String text(boolean[][] shape) {
        var lines = new ArrayList<String>();
        for (var row : shape) {
            var line = new StringBuilder();
            for (boolean on : row) line.append(on ? '#' : '.');
            lines.add(line.toString());
        }
        return String.join("/", lines);
    }

    @Test
    void wrongDataIsRefused() {
        String head = "name;tiles;rows;turns";
        assertThrows(IllegalArgumentException.class, () -> FossilShapes.parse(List.of(head, "Tusk;9;##/##;R0")));
        assertThrows(IllegalArgumentException.class, () -> FossilShapes.parse(List.of(head, "Tusk;3;##/#;R0")));
        assertThrows(IllegalArgumentException.class, () -> FossilShapes.parse(List.of(head, "Tusk;4;##/##;R45")));
        assertThrows(IllegalArgumentException.class, () -> FossilShapes.parse(List.of(head, "Tusk;10;##########;R0")));
        assertThrows(IllegalArgumentException.class,
                () -> FossilShapes.parse(List.of(head, "Tusk;4;##/##;R0", "Tusk;4;##/##;R0")));
    }

    @Test
    void progressSettlesTheFossilRoundedOrCutOff() {
        long tile = 1L << 22;
        for (var fossil : FossilShapes.ALL) {
            for (int tiles = 1; tiles < fossil.tiles(); tiles++) {
                double exact = 100.0 * tiles / fossil.tiles();
                for (double shown : new double[] {Math.floor(exact * 10) / 10, Math.round(exact * 10) / 10.0,
                        Math.ceil(exact * 10) / 10}) {
                    assertTrue(board((1L << tiles) - 1, 0, 9, shown).progressFits(fossil.tiles()), fossil + " " + shown);
                }
            }
        }
        assertEquals(List.of("Ugly"), names(solve(board(tile, 0, 17, 6.2))));
        assertEquals(List.of("Ugly"), names(solve(board(tile, 0, 17, 6.3))));
        assertEquals(List.of("Footprint"), names(solve(board(tile, 0, 17, 7.7))));
        assertEquals(List.of("Tusk"), names(solve(board(tile, 0, 17, 12.5))));
        assertEquals(List.of("Tusk"), names(solve(new FossilBoard(tile, 0, 17, 13, 1))));
        // A whole number can mean two fossils. Both stay.
        assertEquals(java.util.Set.of("Spine", "Footprint"),
                java.util.Set.copyOf(names(solve(new FossilBoard(tile, 0, 17, 8, 1)))));
        assertEquals(6, solve(board(tile, 0, 17, -1)).fossils().size());
    }

    private static List<String> names(FossilPlan.Plan plan) {
        return plan.fossils().stream().map(FossilPlan.Odds::name).toList();
    }

    @Test
    void theTrueFossilIsNeverRuledOut() {
        var random = new Random(418);
        for (var fossil : FossilShapes.ALL) {
            for (long place : fossil.places()) {
                long dug = 0;
                for (int i = 0; i < 20; i++) {
                    dug |= 1L << random.nextInt(FossilShapes.TILES);
                    if ((place & ~dug) == 0) break;
                    var plan = solve(seen(fossil, place, dug, 40));
                    assertEquals(State.DIG, plan.state());
                    assertTrue(names(plan).contains(fossil.name()));
                    if ((place & dug) != 0) assertEquals(List.of(fossil.name()), names(plan));
                    assertEquals(0, plan.certain() & ~place, "a certain tile must be fossil");
                    assertEquals(0, plan.certain() & dug);
                    assertEquals(0, dug >> plan.best() & 1, "never a tile twice");
                    assertEquals(1, plan.fossils().stream().mapToDouble(FossilPlan.Odds::chance).sum(), 1e-9);
                }
            }
        }
    }

    @Test
    void endStates() {
        var tusk = fossil("Tusk");
        long place = tusk.places()[7];
        long one = Long.lowestOneBit(place);
        // Everything but one tile: that one is certain.
        var last = solve(seen(tusk, place, place & ~one, 1));
        assertEquals(State.DIG, last.state());
        assertEquals(Long.numberOfTrailingZeros(one), last.best());
        assertEquals(one, last.certain());
        assertEquals(1, last.finish(), 1e-9);
        assertEquals(1, last.needed());
        // Two tiles left with one charge.
        long two = one | Long.lowestOneBit(place & ~one);
        var lost = solve(seen(tusk, place, place & ~two, 1));
        assertEquals(State.LOST, lost.state());
        assertEquals(-1, lost.best());
        assertEquals(2, lost.needed());
        assertEquals(State.LOST, solve(board(0, 0, 7, 0)).state());
        assertEquals(State.DIG, solve(board(0, 0, 8, 0)).state());
        assertEquals(State.LOST, solve(board(0, 1, 7, 0)).state());
        assertTrue(board(0, 0, 0, 0).over());
        assertTrue(board(1, 0, 3, 100).over());
        assertFalse(board(1, 0, 3, 12.5).over());
        // The corners hold no known shape together, and 11.1% is no known size.
        assertEquals(State.UNKNOWN, solve(board(1L | 1L << 8, 0, 9, 12.5)).state());
        assertEquals(State.UNKNOWN, solver.solve(board(1L << 22, 0, 9, 11.1),
                solver.narrow(board(1L << 22, 0, 9, 11.1), solver.allKinds()), -1).state());
        assertEquals(State.UNKNOWN, solve(board(0, FULL & ~1, 9, 0)).state());
    }

    @Test
    void aLateProgressLineKeepsTheFossil() {
        var webbed = fossil("Webbed");
        long place = webbed.places()[3];
        long first = Long.lowestOneBit(place), second = Long.lowestOneBit(place & ~first);
        int kinds = solver.narrow(board(first, 0, 12, 10), solver.allKinds());
        assertEquals(1, Integer.bitCount(kinds));
        assertEquals(kinds, solver.narrow(board(first | second, 0, 11, 10), kinds));
        assertEquals(kinds, solver.narrow(board(first | second, 0, 11, 20), kinds));
        assertEquals(solver.allKinds(), solver.narrow(board(0, 0, 11, 0), kinds), "a new dig starts over");
    }

    @Test
    void theMarkStaysOnATie() {
        // Tusk and its best tiles, late in the dig: any tile that is as good as the marked one keeps the mark.
        var start = board(1L << 22, 0, 40, 12.5);
        int kinds = solver.narrow(start, solver.allKinds());
        var plan = solver.solve(start, kinds, -1);
        assertEquals(plan, solver.solve(start, kinds, plan.best()));
        assertEquals(plan, new FossilPlan().solve(start, kinds, -1), "no memory in the answer");
    }

    // ---- How good it is, over every fossil and every way it can lie

    private static final int UNLIMITED = 54;

    /** Digs until the fossil is out, per way it can lie, following a rule from the first tile. */
    private static int digs(FossilShapes.Fossil fossil, long place, int charges, ToIntFunction<FossilBoard> rule) {
        long dug = 0;
        for (int n = 0; n < charges; n++) {
            int tile = rule.applyAsInt(seen(fossil, place, dug, charges - n));
            if (tile < 0) return Integer.MAX_VALUE;
            dug |= 1L << tile;
            if ((place & ~dug) == 0) return n + 1;
        }
        return Integer.MAX_VALUE;
    }

    /** What the greenest tile of a solver that counts places says: most remaining places, first on a tie. */
    private int likeliest(FossilBoard board) {
        int kinds = solver.narrow(board, solver.allKinds()), best = -1, most = 0;
        for (int tile = 0; tile < FossilShapes.TILES; tile++) {
            if (((board.found() | board.empty()) >> tile & 1) != 0) continue;
            int count = 0;
            for (int f = 0; f < FossilShapes.ALL.size(); f++) {
                if ((kinds >> f & 1) == 0) continue;
                for (long place : FossilShapes.ALL.get(f).places()) {
                    if ((place & board.found()) == board.found() && (place & board.empty()) == 0
                            && (place >> tile & 1) != 0) count++;
                }
            }
            if (count > most) {
                most = count;
                best = tile;
            }
        }
        return best;
    }

    /** Share finished and the average digs of the finished ones, each fossil and each way it lies equally likely. */
    private double[] rate(int charges, boolean fossilsEqual, ToIntFunction<FossilBoard> rule) {
        var known = new HashMap<FossilBoard, Integer>();
        ToIntFunction<FossilBoard> remembered = b -> {
            Integer tile = known.get(b);
            if (tile == null) known.put(b, tile = rule.applyAsInt(b));
            return tile;
        };
        double done = 0, digs = 0, all = 0;
        for (var fossil : FossilShapes.ALL) {
            double weight = fossilsEqual ? fossil.weight() : 1;
            for (long place : fossil.places()) {
                all += weight;
                int n = digs(fossil, place, charges, remembered);
                if (n == Integer.MAX_VALUE) continue;
                done += weight;
                digs += weight * n;
            }
        }
        return new double[] {done / all, digs / done};
    }

    @Test
    void finishesMoreFossilsThanTheLikeliestTile() {
        double ours = 0, theirs = 0;
        for (int charges = 8; charges <= 18; charges++) {
            var plan = rate(charges, true, b -> solve(b).best());
            var likely = rate(charges, true, this::likeliest);
            var other = rate(charges, false, b -> solve(b).best());
            var otherLikely = rate(charges, false, this::likeliest);
            System.out.printf(Locale.ROOT, "FOSSIL %d charges: finishes %.1f%% (likeliest tile %.1f%%),"
                            + " every place equally likely %.1f%% (%.1f%%)%n", charges, plan[0] * 100, likely[0] * 100,
                    other[0] * 100, otherLikely[0] * 100);
            assertTrue(plan[0] >= likely[0] - 1e-9, charges + " charges");
            assertEquals(plan[0], solve(board(0, 0, charges, 0)).finish(), 1e-9, "the chance shown is the true one");
            ours += plan[0];
            theirs += likely[0];
        }
        assertTrue(ours > theirs + 0.2, ours + " " + theirs);
        assertEquals(1, rate(18, true, b -> solve(b).best())[0], 1e-9);
        double digs = rate(UNLIMITED, true, b -> solve(b).best())[1];
        double likelyDigs = rate(UNLIMITED, true, this::likeliest)[1];
        System.out.printf(Locale.ROOT, "FOSSIL digs without a limit: %.2f (likeliest tile %.2f)%n", digs, likelyDigs);
        assertTrue(digs < likelyDigs + 0.1);
    }

    /** The search that made fossil_openings.csv, narrower. Run it wider after a change to the shapes. */
    @Test
    void noShortSearchBeatsTheOpenings() {
        record Node(long empty, double value) {}
        int width = 25;
        for (int charges = 8; charges <= 18; charges++) {
            var line = List.of(new Node(0, 0));
            double best = 0;
            for (int left = charges; left >= 8; left--) {
                var next = new HashMap<Long, Node>();
                for (var node : line) {
                    for (int tile = 0; tile < FossilShapes.TILES; tile++) {
                        double value = 0;
                        for (int f = 0; f < FossilShapes.ALL.size(); f++) {
                            var fossil = FossilShapes.ALL.get(f);
                            long hit = 0;
                            for (int i = 0; i < fossil.places().length; i++) {
                                if ((fossil.places()[i] & node.empty()) == 0) hit |= 1L << i & fossil.on()[tile];
                            }
                            value += fossil.weight() * solver.wins(f, hit, left - fossil.tiles());
                        }
                        if (value > 0) next.merge(node.empty() | 1L << tile, new Node(node.empty() | 1L << tile,
                                node.value() + value), (a, b) -> a.value() >= b.value() ? a : b);
                    }
                }
                line = next.values().stream().sorted(Comparator.comparingDouble((Node n) -> -n.value())
                        .thenComparingLong(Node::empty)).limit(width).toList();
                for (var node : line) best = Math.max(best, node.value());
            }
            double shown = solve(board(0, 0, charges, 0)).finish();
            assertTrue(best / FossilShapes.ALL.size() <= shown + 1e-9, charges + ": " + best + " " + shown);
        }
    }

    /** Counts boards worked out, which does not depend on the machine. */
    @Test
    void theWorkStaysSmall() {
        var random = new Random(418);
        long worstFirst = 0, worstOff = 0, worstOpening = 0;
        for (int charges = 8; charges <= 24; charges++) {
            var opening = new FossilPlan();
            opening.solve(board(0, 0, charges, 0), opening.allKinds(), -1);
            worstOpening = Math.max(worstOpening, opening.work);
            for (var fossil : FossilShapes.ALL) {
                for (int tile = 0; tile < FossilShapes.TILES; tile++) {
                    if (fossil.on()[tile] == 0) continue;
                    var fresh = new FossilPlan();
                    var board = board(1L << tile, 0, charges, 100.0 / fossil.tiles());
                    fresh.solve(board, fresh.narrow(board, fresh.allKinds()), -1);
                    worstFirst = Math.max(worstFirst, fresh.work);
                }
            }
            for (int i = 0; i < 40; i++) {
                long empty = 0;
                for (int n = 1 + random.nextInt(5); n > 0; n--) empty |= 1L << random.nextInt(FossilShapes.TILES);
                var fresh = new FossilPlan();
                fresh.solve(board(0, empty, charges, 0), fresh.allKinds(), -1);
                worstOff = Math.max(worstOff, fresh.work);
            }
        }
        System.out.println("FOSSIL work: opening " + worstOpening + ", after the first tile " + worstFirst
                + ", off the opening " + worstOff);
        var solver = new FossilPlan();
        long[] times = new long[2_000];
        for (int i = 0; i < times.length; i++) {
            solver = new FossilPlan();
            long start = System.nanoTime();
            solver.solve(board(0, 1L << random.nextInt(54) | 1L << random.nextInt(54), 8 + random.nextInt(12), 0),
                    solver.allKinds(), -1);
            times[i] = System.nanoTime() - start;
        }
        System.out.println("FOSSIL first ms " + times[0] / 1e6 + " " + times[1] / 1e6 + ", later worst "
                + Arrays.stream(times).skip(1000).max().orElse(0) / 1e6 + ", mean "
                + Arrays.stream(times).skip(1000).average().orElse(0) / 1e6);
        assertTrue(Math.max(worstFirst, Math.max(worstOff, worstOpening)) < 20_000);
    }
}
