package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.features.everyday.FruitBoard.Fruit;
import java.util.*;
import java.util.function.LongSupplier;

/** A bounded rejection sampler. Empty stairs have unknown original contents but cannot be picked. */
final class FruitSolver {
    private static final Fruit[] TYPES = Fruit.values();
    record Result(int pick, double[] bombs, Fruit[] likely, String mode, long expected,
                  int attempts, int kept, boolean low) {}

    static Result solve(FruitBoard board, long budget) {
        return solve(board, budget, System::nanoTime);
    }

    static Result solve(FruitBoard board, long budget, LongSupplier clock) {
        long begin = clock.getAsLong();
        Fruit[] deal = board.cells.clone();
        int[] slots = new int[49];
        int size = 0;
        long seed = 17;
        for (int i = 0; i < deal.length; i++) {
            if (deal[i] == null) slots[size++] = i;
            seed = seed*31 + (deal[i] == null ? 0 : deal[i].ordinal()+1);
        }
        var rng = new SplittableRandom(seed);
        int[] left = new int[TYPES.length];
        for (Fruit f : TYPES) left[f.ordinal()] = Math.max(0, f.count-board.count(f,false));
        int index = 0;
        for (Fruit f : TYPES) {
            for (int j = 0; j < left[f.ordinal()] && index < size; j++) deal[slots[index++]] = f;
        }
        int[][] counts = new int[49][TYPES.length];
        int attempts = 0, kept = 0;
        // Stop at a fixed sample count on common boards so spare CPU time never alters a pick.
        while (attempts < Math.min(4000, budget) && kept < 256 && clock.getAsLong()-begin < 3_000_000) {
            attempts++;
            for (int j = size-1; j > 0; j--) {
                int a = slots[j], b = slots[rng.nextInt(j+1)];
                Fruit tmp = deal[a];
                deal[a] = deal[b];
                deal[b] = tmp;
            }
            if (!fits(board, deal)) continue;
            for (int j = 0; j < size; j++) counts[slots[j]][deal[slots[j]].ordinal()]++;
            kept++;
        }
        boolean low = kept < 50;
        double[] bombs = new double[49];
        Fruit[] likely = new Fruit[49];
        double[] points = Arrays.stream(TYPES).mapToDouble(board::points).toArray();
        double best = -Double.MAX_VALUE;
        long expected = 0;
        int pick = -1;
        String mode = "Mines";
        for (int j = 0; j < size && board.digs < 15; j++) {
            int i = slots[j];
            if (board.empty[i]) continue;
            double value = 0;
            int[] weights = low ? left : counts[i];
            int total = low ? size : kept;
            for (Fruit f : TYPES) {
                double chance = (double)weights[f.ordinal()]/total;
                if (chance > .6) likely[i] = f;
                value += points[f.ordinal()]*chance;
            }
            bombs[i] = (double) weights[Fruit.Bomb.ordinal()]/total;
            double risk = bombs[i] + (double)weights[Fruit.Rum.ordinal()]/total;
            int hidden = 0;
            for (int n : FruitBoard.NEAR[i]) if (!board.empty[n] && board.cells[n] == null) hidden++;
            double utility = value + hidden*6 - (board.previous() == Fruit.Coconut ? 0 : 350*risk);
            if (utility > best) {
                best = utility;
                pick = i;
                expected = Math.round(value);
                mode = hidden > 1 && risk < .4 ? "Anchor" : "Mines";
            }
        }
        return new Result(pick,bombs,likely,mode,expected,attempts,kept,low);
    }

    private static boolean fits(FruitBoard board, Fruit[] deal) {
        for (var clue : board.clues) {
            int bombs = 0;
            boolean found = false;
            for (int i : clue.neighbors()) {
                Fruit f = deal[i];
                if (f == Fruit.Bomb) bombs++;
                if (clue.bombs() >= 0 || !f.edible()) continue;
                if (clue.best() == null || rank(f) > rank(clue.best())) return false;
                if (f == clue.best()) found = true;
            }
            if (clue.bombs() >= 0 && bombs != clue.bombs() || clue.best() != null && !found) return false;
        }
        return true;
    }

    private static int rank(Fruit f) { return f == Fruit.Apple ? 0 : f.points; }
}
