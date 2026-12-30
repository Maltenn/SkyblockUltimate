package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Whether the advice is worth following: the same 100 made-up dungeons with and without it. The numbers of the planner before
 * (#1624) and of this one are in docs/dungeons.md. Its constants were chosen here.
 */
class TeamSimTest {
    private static final int RUNS = 100;

    /** Seconds until all is cleared and every secret is found, on average. */
    private static double mean(IntFunction<List<TeamSim.Way>> team) {
        return IntStream.range(0, RUNS).parallel().map(seed -> new TeamSim(seed, team.apply(seed)).run(1).done())
                .average().orElseThrow();
    }

    /** The first {@code planned} of {@code size} follow the advice. */
    private static List<TeamSim.Way> team(int seed, int size, int planned) {
        var out = new ArrayList<TeamSim.Way>();
        for (int i = 0; i < size; i++) out.add(i < planned ? new RolePlanner()::next : TeamSim.human(seed * 31L + i));
        return out;
    }

    @Test void theMoreFollowItTheFaster() {
        double none = mean(s -> team(s, 5, 0)), one = mean(s -> team(s, 5, 1)), all = mean(s -> team(s, 5, 5));
        String seen = none + " s without, " + one + " s with one, " + all + " s with five";
        assertTrue(one < none * .85, seen);
        assertTrue(all < one * .92, seen);
        assertTrue(all < 260, seen);
    }

    @Test void aloneTooItIsFaster() {
        double without = mean(s -> team(s, 1, 0)), with = mean(s -> team(s, 1, 1));
        assertTrue(with < without * .97, without + " s without, " + with + " s with it");
    }
}
