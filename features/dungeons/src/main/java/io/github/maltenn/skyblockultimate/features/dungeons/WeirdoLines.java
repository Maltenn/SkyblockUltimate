package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.WeirdoStatement.*;

import io.github.maltenn.skyblockultimate.api.skyblock.WeirdoPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class WeirdoLines {
    /** Source: Skyblocker ThreeWeirdos.java; OBSERVED */
    static final TextPattern JOIN = TextPattern.of("chat.dungeon.weirdos.join",
            "(?i)(?:[.!?]+\\s*|,?\\s+and\\s+|,?\\s+also,\\s*)(?:also,\\s*)?", ". Also, ", ", and ", "!");
    private final Function<TextPattern, Pattern> effective;

    WeirdoLines(Function<TextPattern, Pattern> effective) {
        this.effective = effective;
    }

    Optional<Line> parse(String text) {
        List<Clause> clauses = new ArrayList<>();
        for (String part : JOIN.compiled().split(CluePatterns.ALSO.compiled().matcher(text.strip()).replaceFirst(""))) {
            Clause clause = match(part.strip());
            if (clause == null) {
                return Optional.empty();
            }
            clauses.add(clause);
        }
        return clauses.isEmpty() ? Optional.empty() : Optional.of(new Line(List.copyOf(clauses)));
    }

    private Clause match(String part) {
        for (var type : WeirdoPatterns.values()) {
            var m = effective.apply(type.pattern()).matcher(part);
            if (m.matches()) {
                if (!m.namedGroups().containsKey("other")) {
                    return new Clause(type, null);
                }
                String other = m.group("other");
                if (other == null && m.namedGroups().containsKey("owner")) {
                    other = m.group("owner");
                }
                if (other == null) {
                    return null;
                }
                return new Clause(type, other);
            }
        }
        return null;
    }

    // Keep symbolic groups until all current speakers and named references have been collected.
    record Line(List<Clause> clauses) {
        Stream<String> others() {
            return clauses.stream().flatMap(c -> Stream.ofNullable(c.other()));
        }

        WeirdoStatement expand(String speaker, Set<String> names) {
            var roster = WeirdoSolver.roster(names);
            List<WeirdoStatement> terms = clauses.stream().map(c -> c.expand(speaker, roster)).toList();
            return terms.size() == 1 ? terms.getFirst() : new All(terms);
        }
    }

    record Clause(WeirdoPatterns type, String other) {
        WeirdoStatement expand(String speaker, Set<String> roster) {
            return switch (type) {
                case SELF_HOLDS -> new Holds(new Self());
                case SELF_NOT -> new Not(new Holds(new Self()));
                case OTHER_HOLDS -> new Holds(new Named(other));
                case OTHER_NOT -> new Not(new Holds(new Named(other)));
                case OTHER_TRUTHFUL -> new Truthful(new Named(other));
                case OTHER_LYING -> new Not(new Truthful(new Named(other)));
                case SELF_TRUTHFUL -> new Truthful(new Self());
                case NONE_HOLD -> new Not(new AtLeast(1, roster.stream()
                        .<WeirdoStatement>map(n -> new Holds(new Named(n))).toList()));
                case ALL_TRUTHFUL -> new All(truths(roster, speaker, false));
                case ONE_TRUTHFUL -> new AtLeast(1, truths(roster, speaker, false));
                case BOTH_TRUTHFUL -> new All(truths(roster, speaker, true));
                case SOME_LIAR -> new AtLeast(1, truths(roster, speaker, true).stream()
                        .<WeirdoStatement>map(Not::new).toList());
            };
        }

        private static List<WeirdoStatement> truths(Set<String> roster, String speaker, boolean others) {
            return roster.stream().filter(n -> !others || !n.equals(speaker))
                    .<WeirdoStatement>map(n -> new Truthful(new Named(n))).toList();
        }
    }
}
