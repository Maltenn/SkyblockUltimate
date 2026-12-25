package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Warps to every island, after half an hour of made-up play so that the player's files hold something. Hypixel opens
 * a new connection for each, so a warp stops every feature and starts those of the new island, all in one frame.
 *
 * <p>Each island is its own kind of work: a feature that runs on one island only is not averaged away.
 */
final class Warps {
    /** Hypixel's own names (docs/game-state.md). */
    static final List<String> ISLANDS = List.of("dynamic", "hub", "garden", "dungeon_hub", "dungeon", "farming_1",
            "foraging_1", "foraging_2", "foraging_3", "mining_1", "mining_2", "mining_3", "crystal_hollows", "mineshaft",
            "combat_1", "combat_3", "crimson_isle", "kuudra", "fishing_1", "winter", "rift", "safari", "lotus_atoll",
            "dark_auction");
    private static final int PLAYED_TICKS = 36_000;
    private static final String WORK = "warp to ";
    private static final int SHOWN = 12;
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";

    private Warps() {
    }

    /**
     * What each feature takes of a warp, with {@code extra} modules beside the mod's own. The bytes are those of the
     * last of {@code rounds} tours, the time is each one's fastest tour.
     */
    static Bench.Shares shares(Path folder, int rounds, ModuleDescriptor... extra) {
        List<ModuleDescriptor> modules = new ArrayList<>(Bench.modules());
        modules.addAll(List.of(extra));
        var session = new LongSession(folder, modules.toArray(ModuleDescriptor[]::new));
        session.play(PLAYED_TICKS);
        ReplayHarness game = session.game();
        int errors = game.errors().size();
        List<Bench.Shares> tours = new ArrayList<>();
        for (int i = 0; i < rounds; i++) {
            int round = i;
            tours.add(Bench.round((painter, table) -> tour(game, round, table)));
        }
        if (game.errors().size() > errors) {
            throw new IllegalStateException("A warp failed: " + game.errors().getLast());
        }
        return Bench.fastest(tours);
    }

    private static void tour(ReplayHarness game, int round, Map<String, Bench.Cost> table) {
        for (String island : ISLANDS) {
            Bench.measure(table, WORK + island, () -> game.warp("mini" + round + island, island, "Apple", PROFILE));
            Bench.measure(table, "2 s after a warp", () -> game.ticks(40));
        }
    }

    static boolean isWarp(String work) {
        return work.startsWith(WORK);
    }

    private record Worst(CostMeter.Cost cost, String island) {
    }

    /** One line an island with all features together, then the costliest features, each on its worst island. */
    static void print(Bench.Shares shares) {
        Map<Id, Worst> worst = new HashMap<>();
        System.out.printf("%n%-24s %9s %10s %9s%n", "work", "us", "bytes", "features");
        shares.owners().forEach((work, all) -> {
            List<CostMeter.Cost> costs = all.stream().filter(Budget::onClientThread).toList();
            long count = shares.counts().get(work);
            System.out.printf(Locale.ROOT, "%-24s %9.0f %10d %9d%n", work,
                    costs.stream().mapToLong(CostMeter.Cost::nanos).sum() / 1e3 / count,
                    costs.stream().mapToLong(CostMeter.Cost::bytes).sum() / count, costs.size());
            if (isWarp(work)) {
                costs.forEach(cost -> worst.merge(cost.owner(), new Worst(cost, work.substring(WORK.length())),
                        (a, b) -> a.cost.bytes() >= b.cost.bytes() ? a : b));
            }
        });
        System.out.printf("%n%-38s %-18s %9s %9s%n", "costliest at a warp", "worst at", "us", "bytes");
        worst.values().stream().sorted(Comparator.comparingLong(one -> -one.cost.bytes())).limit(SHOWN)
                .forEach(one -> System.out.printf(Locale.ROOT, "%-38s %-18s %9.1f %9d%n", one.cost.owner(), one.island,
                        one.cost.nanos() / 1e3, one.cost.bytes()));
    }
}
