package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where to dig next so that the fossil comes out before the charges run out.
 *
 * <p>A tile that is fossil costs nothing extra, since it has to be dug anyway. Only misses use up spare charges, so
 * a fossil of 8 tiles with 11 charges allows 3 misses. Once the fossil is known (one white tile and the progress
 * percentage settle that), {@link #wins} counts exactly how many of the ways it can still lie are won by the best
 * order of digs. Before the first white tile every dig so far missed, so the plan is one fixed list: a searched
 * opening by charges, and off that list the tile that wins the most right away, step by step.
 */
final class FossilPlan {
    /** {@code DONE}: every tile of it is out, whatever the progress line still says. */
    enum State { DIG, LOST, DONE, UNKNOWN }

    /** @param chance how likely it is this fossil, 0 to 1 */
    record Odds(String name, double chance) {}

    /**
     * @param best the tile to dig, or -1
     * @param chance the chance that {@code best} is fossil
     * @param certain tiles that must be fossil
     * @param good other tiles nearly as likely as {@code best}, for a faint shade
     * @param places ways the fossil can still lie
     * @param finish the chance to get it out with the charges left, or -1 when only a bound is known
     * @param needed the fewest digs that could finish it
     */
    record Plan(State state, List<Odds> fossils, int best, double chance, long certain, long good, int places,
                double finish, int needed) {}

    private static final Plan UNKNOWN = new Plan(State.UNKNOWN, List.of(), -1, 0, 0, 0, 0, 0, 0);
    /** Bounds the memory of won counts. They stay true for good, so they are kept between digs. */
    private static final int REMEMBERED = 60_000;

    private final List<FossilShapes.Fossil> fossils;
    private final Map<Long, Integer>[] won;
    private int remembered;
    private double[] chances = new double[FossilShapes.TILES];
    /** Boards worked out since the start, for the tests that bound the work. */
    long work;

    FossilPlan() { this(FossilShapes.ALL); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    FossilPlan(List<FossilShapes.Fossil> fossils) {
        this.fossils = fossils;
        won = new Map[fossils.size() * 64];
    }

    /**
     * @param kinds which fossils may still be meant, as bits over the list; see {@link #narrow}
     * @param before the tile marked last time, kept when it is as good as any other, or -1
     */
    Plan solve(FossilBoard board, int kinds, int before) { return solve(board, kinds, before, false); }

    /**
     * @param avoid mark the tile least likely to be fossil, for those who dig for the treasures between. Such a plan has no
     *     {@code finish}, {@code needed} and {@code certain}, and {@code good} are the tiles as safe as the marked one
     */
    Plan solve(FossilBoard board, int kinds, int before, boolean avoid) {
        long[] ways = ways(board, kinds);
        double total = 0;
        int places = 0, needed = Integer.MAX_VALUE, found = Long.bitCount(board.found());
        for (int f = 0; f < ways.length; f++) {
            if (ways[f] == 0) continue;
            total += fossils.get(f).weight() * Long.bitCount(ways[f]);
            places += Long.bitCount(ways[f]);
            needed = Math.min(needed, fossils.get(f).tiles() - found);
        }
        if (places == 0) {
            chances = new double[FossilShapes.TILES];
            return UNKNOWN;
        }
        var odds = new ArrayList<Odds>();
        for (int f = 0; f < ways.length; f++) {
            if (ways[f] != 0) odds.add(new Odds(fossils.get(f).name(),
                    fossils.get(f).weight() * Long.bitCount(ways[f]) / total));
        }
        odds.sort(Comparator.comparingDouble((Odds o) -> -o.chance()));

        var chance = chances = new double[FossilShapes.TILES];
        long certain = 0, open = ~(board.found() | board.empty());
        for (int tile = 0; tile < chance.length; tile++) {
            if ((open >> tile & 1) == 0) continue;
            int covered = 0;
            for (int f = 0; f < ways.length; f++) {
                int n = Long.bitCount(ways[f] & fossils.get(f).on()[tile]);
                covered += n;
                chance[tile] += fossils.get(f).weight() * n / total;
            }
            if (covered == places) certain |= 1L << tile;
        }
        if (found > 0 && java.util.Arrays.stream(chance).allMatch(c -> c == 0)) {
            return new Plan(State.DONE, List.copyOf(odds), -1, 0, 0, 0, places, 1, 0);
        }
        if (avoid) return safest(List.copyOf(odds), chance, open, before, places);
        int best;
        double finish;
        if (found == 0) {
            int[] opening = opening(board);
            var reached = new Reached();
            best = opening != null ? follow(ways, opening, Long.bitCount(board.empty()), board.charges(), reached)
                    : greedy(ways, board.charges(), chance, before, reached);
            finish = reached.value / total;
        } else {
            double[] result = afterFirst(ways, board.charges() + found, chance, before);
            best = (int) result[0];
            finish = Long.bitCount(kindsOf(ways)) == 1 || result[1] == 0 ? result[1] / total : -1;
        }
        if (best < 0 || finish == 0) {
            return new Plan(State.LOST, List.copyOf(odds), -1, 0, 0, 0, places, 0, needed);
        }
        // Certain tiles teach nothing and cost no spare charge, so their order is free. First is safest:
        // a miss there says the shape is not one we know before more charges are gone.
        if (certain != 0) {
            best = before >= 0 && (certain >> before & 1) != 0 ? before : Long.numberOfTrailingZeros(certain);
        }
        long good = 0;
        for (int tile = 0; tile < chance.length; tile++) {
            if (tile != best && (certain >> tile & 1) == 0 && chance[tile] > 0
                    && chance[tile] >= chance[best] * 0.75) good |= 1L << tile;
        }
        return new Plan(State.DIG, List.copyOf(odds), best, chance[best], certain, good, places, finish, needed);
    }

    /** How likely this tile is fossil on the board solved last, 0 to 1. */
    double chanceAt(int tile) { return chances[tile]; }

    private static Plan safest(List<Odds> odds, double[] chance, long open, int before, int places) {
        int best = before >= 0 && (open >> before & 1) != 0 ? before : -1;
        for (int tile = 0; tile < chance.length; tile++) {
            if ((open >> tile & 1) != 0 && (best < 0 || chance[tile] < chance[best] - 1e-12)) best = tile;
        }
        if (best < 0) return UNKNOWN;
        long good = 0;
        for (int tile = 0; tile < chance.length; tile++) {
            if (tile != best && (open >> tile & 1) != 0 && chance[tile] <= chance[best] + 1e-12) good |= 1L << tile;
        }
        return new Plan(State.DIG, odds, best, chance[best], 0, good, places, -1, 0);
    }

    /**
     * Which fossils this board can still be, from what was known before it. A progress line that lags one dig behind
     * does not overrule a fossil that was settled earlier in the same dig.
     *
     * @return 0 when no known fossil agrees
     */
    int narrow(FossilBoard board, int before) {
        if (board.found() == 0) return allKinds();
        int agreed = agreeing(board, before);
        if (agreed != 0) return agreed;
        if (before != allKinds() && kindsOf(ways(board, before)) != 0) return before;
        return agreeing(board, allKinds());
    }

    private int agreeing(FossilBoard board, int kinds) {
        int left = 0;
        long[] ways = ways(board, kinds);
        for (int f = 0; f < ways.length; f++) {
            if (ways[f] != 0 && board.progressFits(fossils.get(f).tiles())) left |= 1 << f;
        }
        return left;
    }

    int allKinds() { return (1 << fossils.size()) - 1; }

    private static int kindsOf(long[] ways) {
        int kinds = 0;
        for (int f = 0; f < ways.length; f++) if (ways[f] != 0) kinds |= 1 << f;
        return kinds;
    }

    private long[] ways(FossilBoard board, int kinds) {
        var ways = new long[fossils.size()];
        for (int f = 0; f < ways.length; f++) {
            if ((kinds >> f & 1) == 0) continue;
            long[] places = fossils.get(f).places();
            for (int i = 0; i < places.length; i++) {
                if ((places[i] & board.found()) == board.found() && (places[i] & board.empty()) == 0) ways[f] |= 1L << i;
            }
        }
        return ways;
    }

    private static final class Reached { double value; }

    /** The searched list, if the empty tiles so far are exactly its start. */
    private static int[] opening(FossilBoard board) {
        int dug = Long.bitCount(board.empty());
        int[] tiles = FossilShapes.OPENINGS.get(Math.min(board.charges() + dug, FossilShapes.MOST_CHARGES));
        if (tiles == null || tiles.length <= dug) return null;
        long start = 0;
        for (int i = 0; i < dug; i++) start |= 1L << tiles[i];
        return start == board.empty() ? tiles : null;
    }

    private int follow(long[] ways, int[] tiles, int from, int charges, Reached reached) {
        for (int i = from; i < tiles.length; i++) {
            reached.value += winsNow(ways, tiles[i], charges--);
            ways = without(ways, tiles[i]);
        }
        return tiles[from];
    }

    /** Off the list: each dig takes the tile that wins the most if it is the first hit, then the likeliest. */
    private int greedy(long[] ways, int charges, double[] chance, int before, Reached reached) {
        int first = -1;
        for (int step = 0; charges > 0; step++, charges--) {
            int best = -1;
            double most = 0;
            for (int tile = 0; tile < FossilShapes.TILES; tile++) {
                double value = winsNow(ways, tile, charges);
                if (value <= 0) continue;
                if (step == 0) value += 1e-6 * chance[tile];
                if (value > most + 1e-12 || step == 0 && tile == before && value > most - 1e-12) {
                    most = value;
                    best = tile;
                }
            }
            if (best < 0) break;
            if (step == 0) first = best;
            reached.value += winsNow(ways, best, charges);
            ways = without(ways, best);
        }
        return first;
    }

    private long[] without(long[] ways, int tile) {
        var next = new long[ways.length];
        for (int f = 0; f < ways.length; f++) next[f] = ways[f] & ~fossils.get(f).on()[tile];
        return next;
    }

    /** Weight of everything won if this tile is dug now and is the first hit. */
    private double winsNow(long[] ways, int tile, int charges) {
        double value = 0;
        for (int f = 0; f < ways.length; f++) {
            var fossil = fossils.get(f);
            long hit = ways[f] & fossil.on()[tile];
            if (hit != 0) value += fossil.weight() * wins(f, hit, charges - fossil.tiles());
        }
        return value;
    }

    /**
     * The tile whose two outcomes win the most together, the likeliest among equals, and that weight. Exact for one fossil; without a readable
     * percentage several can be left, and then each is counted as if it were known, which is a bound.
     *
     * @param charges charges left plus tiles found
     */
    private double[] afterFirst(long[] ways, int charges, double[] chance, int before) {
        double now = 0;
        for (int f = 0; f < ways.length; f++) {
            now += fossils.get(f).weight() * wins(f, ways[f], charges - fossils.get(f).tiles());
        }
        // Likeliest first, the marked tile first among equals. Nothing beats `now`, so the first to reach it is it.
        int best = -1;
        double most = -1;
        long left = 0;
        for (int tile = 0; tile < FossilShapes.TILES; tile++) if (chance[tile] > 0) left |= 1L << tile;
        while (left != 0 && most < now - 1e-9) {
            int tile = before >= 0 && (left >> before & 1) != 0 ? before : Long.numberOfTrailingZeros(left);
            for (int other = 0; other < FossilShapes.TILES; other++) {
                if ((left >> other & 1) != 0 && chance[other] > chance[tile] + 1e-12) tile = other;
            }
            left &= ~(1L << tile);
            double value = 0;
            for (int f = 0; f < ways.length; f++) {
                if (ways[f] == 0) continue;
                var fossil = fossils.get(f);
                long hit = ways[f] & fossil.on()[tile];
                int spare = charges - fossil.tiles();
                value += fossil.weight() * (wins(f, hit, spare) + wins(f, ways[f] & ~hit, spare - 1));
            }
            if (value > most + 1e-12) {
                most = value;
                best = tile;
            }
        }
        return new double[] {best, now};
    }

    /** One list of divisions for each step into {@link #wins}, used again by the next search. */
    private final List<long[]> scratch = new ArrayList<>();
    private int depth;

    /** How many of these places the best order of digs still gets out with this many misses to spare. Exact. */
    int wins(int fossil, long places, int spare) {
        int n = Long.bitCount(places);
        if (spare < 0 || n == 0) return 0;
        // Without a spare charge one has to bet on a single place. A miss never leaves fewer than none.
        if (spare == 0) return 1;
        if (spare >= n - 1) return n;
        int at = fossil * 64 + spare;
        var known = won[at];
        if (known == null) known = won[at] = new HashMap<>();
        Integer before = known.get(places);
        if (before != null) return before;
        work++;
        if (depth == scratch.size()) scratch.add(new long[FossilShapes.TILES + 1]);
        long[] hits = splits(fossil, places, scratch.get(depth++));
        int best = 0;
        for (long hit : hits) {
            if (hit == 0 || best == n) break;
            int inside = Long.bitCount(hit), outside = n - inside;
            if (inside + (spare == 1 ? 1 : outside) <= best) continue;
            int value = wins(fossil, places & ~hit, spare - 1);
            if (value + inside <= best) continue;
            best = Math.max(best, value + wins(fossil, hit, spare));
        }
        depth--;
        if (remembered++ > REMEMBERED) {
            java.util.Arrays.fill(won, null);
            remembered = 0;
        } else {
            known.put(places, best);
        }
        return best;
    }

    /** The different ways a tile can divide these places, most hits first, zeros at the end. */
    private long[] splits(int fossil, long places, long[] result) {
        int count = 0;
        next:
        for (long on : fossils.get(fossil).on()) {
            long hit = places & on;
            if (hit == 0 || hit == places) continue;
            for (int i = 0; i < count; i++) if (result[i] == hit) continue next;
            int i = count++, size = Long.bitCount(hit);
            for (; i > 0 && Long.bitCount(result[i - 1]) < size; i--) result[i] = result[i - 1];
            result[i] = hit;
        }
        result[count] = 0;
        return result;
    }
}
