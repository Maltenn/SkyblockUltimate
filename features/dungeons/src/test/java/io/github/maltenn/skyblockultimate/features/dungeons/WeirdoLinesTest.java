package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.WeirdoPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WeirdoLinesTest {
    private final WeirdoLines lines = new WeirdoLines(TextPattern::compiled);

    private WeirdoStatement parse(String text) {
        return lines.parse(text).orElseThrow().expand("Hope", Set.of("Hope", "Mira", "Evan"));
    }

    @Test
    void examplesSelectTheirOwnClause() {
        for (var type : WeirdoPatterns.values()) {
            for (String example : type.pattern().examples()) {
                assertEquals(type, lines.parse(example).orElseThrow().clauses().getFirst().type(), example);
            }
        }
    }

    @Test
    void wordingAndNewJoins() {
        assertEquals(parse("The reward isn't in my chest!"), parse("The reward is not in my chest."));
        assertEquals(parse("My chest doesn't have it"), parse("My chest does not have the reward"));
        assertEquals(parse("It isn't in Evan's chest"), parse("It is not in Evan's chest"));
        assertEquals(parse("It isn't in Evan's chest"), parse("Evan doesn't have it in his chest"));
        assertEquals(parse("I am telling the truth"), parse("I'm telling the truth"));
        assertEquals(parse("It is in Mira's chest"), parse("Mira has the reward in her chest"));
        assertEquals(parse("Mira has it in their chest"), parse("Mira has it in his chest"));
        assertEquals(parse("Mira lies, and Evan is truthful"), parse("Mira lies. Also, Evan tells the truth!"));
        assertEquals(parse("Mira lies and Evan is truthful"), parse("Mira lies. Evan is truthful!"));
        assertTrue(lines.parse("Mira lies and look over there").isEmpty());
        assertTrue(lines.parse("Welcome, adventurer!").isEmpty());
        assertFalse(WeirdoPatterns.NPC.compiled().matcher("Party > [NPC] Mira: Evan lies").matches());
    }
}
