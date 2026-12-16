package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.WeirdoStatement.*;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class WeirdoSolver {
    // Community rule, still to be checked against complete live puzzles.
    static final Set<Integer> LIARS = Set.of(1);

    enum State { OPEN, NARROWED, SOLVED, SOLVED_LOOSE, CONFLICT }
    record Result(State state, Optional<String> holder, Set<String> possible, Set<String> ruledOut,
            Set<String> liars) {}

    private WeirdoSolver() {}

    static Set<String> roster(Set<String> names) {
        var result = new LinkedHashSet<>(names);
        for (int i = 1; result.size() < 3; i++) {
            result.add("?" + i);
        }
        return result;
    }

    static Result solve(Map<String, WeirdoStatement> clues, Set<String> known) {
        var names = roster(known);
        Result strict = enumerate(clues, names, false);
        return strict.state() == State.CONFLICT ? enumerate(clues, names, true) : strict;
    }

    private static Result enumerate(Map<String, WeirdoStatement> clues, Set<String> names, boolean loose) {
        var possible = new LinkedHashSet<String>();
        var liars = new LinkedHashSet<>(names);
        for (int mask = 0; mask < 8; mask++) {
            if (!loose && !LIARS.contains(Integer.bitCount(mask))) {
                continue;
            }
            var lying = new LinkedHashSet<String>();
            int bit = 1;
            for (String name : names) {
                if ((mask & bit) != 0) {
                    lying.add(name);
                }
                bit <<= 1;
            }
            for (String holder : names) {
                World world = new World(holder, lying);
                if (clues.entrySet().stream().allMatch(e ->
                        world.test(e.getValue(), e.getKey()) != lying.contains(e.getKey()))) {
                    possible.add(holder);
                    liars.retainAll(lying);
                }
            }
        }
        Optional<String> answer = possible.size() == 1
                ? possible.stream().filter(n -> !n.startsWith("?")).findFirst() : Optional.empty();
        if (possible.isEmpty() || (loose && answer.isEmpty())) {
            return new Result(State.CONFLICT, Optional.empty(), Set.of(), Set.of(), Set.of());
        }
        var excluded = new LinkedHashSet<>(names);
        excluded.removeAll(possible);
        State state = clues.isEmpty() ? State.OPEN : answer.isEmpty() ? State.NARROWED
                : loose ? State.SOLVED_LOOSE : State.SOLVED;
        return new Result(state, answer, Set.copyOf(possible), Set.copyOf(excluded), Set.copyOf(liars));
    }

    private record World(String holder, Set<String> lying) {
        private static String resolve(Ref ref, String speaker) {
            return ref instanceof Named(String name) ? name : speaker;
        }

        boolean test(WeirdoStatement statement, String speaker) {
            return switch (statement) {
                case Holds(var ref) -> holder.equals(resolve(ref, speaker));
                case Truthful(var ref) -> !lying.contains(resolve(ref, speaker));
                case Not(var term) -> !test(term, speaker);
                case All(var terms) -> terms.stream().allMatch(t -> test(t, speaker));
                case AtLeast(int n, var terms) -> terms.stream().filter(t -> test(t, speaker)).count() >= n;
            };
        }
    }
}
