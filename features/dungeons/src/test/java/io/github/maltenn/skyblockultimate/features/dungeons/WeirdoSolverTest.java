package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.WeirdoSolver.State.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WeirdoSolverTest {
    private static final Set<String> NAMES = Set.of("Mira", "Hope", "Evan");
    private final WeirdoLines parser = new WeirdoLines(TextPattern::compiled);

    private WeirdoStatement clue(String npc, String text) {
        return parser.parse(text).orElseThrow().expand(npc, NAMES);
    }

    @Test
    void holderSentencesAndTheirExactPartialInformation() {
        for (String text : new String[]{"The reward is not in my chest", "It isn't in any of our chests",
                "My chest doesn't have it, and we are all telling the truth",
                "Both of them are truthful. Also, Hope has the reward in their chest",
                "At least one of them lies and it isn't in Hope's chest",
                "My chest has it and I am telling the truth"}) {
            var first = clue("Mira", text);
            var partial = WeirdoSolver.solve(Map.of("Mira", first), NAMES);
            assertEquals(NARROWED, partial.state(), text);
            assertEquals(text.startsWith("Both") ? Set.of("Mira", "Evan") : NAMES, partial.possible(), text);
            boolean honest = text.startsWith("At least") || text.startsWith("My chest has");
            var full = WeirdoSolver.solve(Map.of("Mira", first,
                    "Hope", clue("Hope", honest ? "None of our chests have it" : "Mira has it"),
                    "Evan", clue("Evan", "Mira has it")), NAMES);
            assertEquals(SOLVED, full.state(), text);
            assertEquals(Optional.of("Mira"), full.holder(), text);
        }
    }

    @Test
    void singleDecisiveConjunction() {
        var only = clue("Mira", "Both of them are truthful and it isn't in my chest");
        var result = WeirdoSolver.solve(Map.of("Mira", only), NAMES);
        assertEquals(SOLVED, result.state());
        assertEquals(Set.of("Mira"), result.possible());
    }

    @Test
    void placeholdersAndLiarEvidence() {
        var two = Set.of("Mira", "Hope");
        assertEquals(OPEN, WeirdoSolver.solve(Map.of(), two).state());
        var result = WeirdoSolver.solve(Map.of("Hope", clue("Hope", "It isn't in Mira's chest")), two);
        assertEquals(Set.of("Mira", "Hope", "?1"), result.possible());
        var none = clue("Hope", "None of our chests have it");
        assertEquals(Set.of("Hope"), WeirdoSolver.solve(Map.of("Hope", none), NAMES).liars());
        var onlyUnknown = WeirdoSolver.solve(Map.of("Hope", none, "Mira",
                clue("Mira", "It isn't in my chest and it isn't in Hope's chest")), two);
        assertEquals(NARROWED, onlyUnknown.state());
        assertEquals(Set.of("?1"), onlyUnknown.possible());
        assertTrue(onlyUnknown.holder().isEmpty());
    }

    @Test
    void looseStillRequiresUnanimity() {
        var none = clue("Mira", "None of our chests have it");
        assertEquals(CONFLICT, WeirdoSolver.solve(Map.of("Mira", none, "Hope", none), NAMES).state());
        var paradox = clue("Evan", "Evan is lying");
        assertEquals(CONFLICT, WeirdoSolver.solve(Map.of("Evan", paradox), NAMES).state());
        var loose = WeirdoSolver.solve(Map.of("Mira", none, "Hope", none, "Evan",
                clue("Evan", "Evan is lying and it isn't in Hope's chest")), NAMES);
        assertEquals(SOLVED_LOOSE, loose.state());
        assertEquals(Optional.of("Hope"), loose.holder());
    }
}
