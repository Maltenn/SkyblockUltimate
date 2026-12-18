package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.DancePatterns;
import java.util.List;
import org.junit.jupiter.api.Test;

class DancePatternsTest {
    @Test void examplesAndNegatives() {
        for (var key : DancePatterns.ALL) {
            for (var example : key.examples()) assertTrue(key.compiled().matcher(example).matches(), example);
            for (var other : List.of("RIFT", "THE RIFT IS COLLAPSING"))
                assertFalse(key.compiled().matcher(other).matches());
        }
        for (var other : List.of("Keep it up!", "It's happening!", "Jump +", "MoveandStand", "Jump! Punch!"))
            assertTrue(DanceStep.parse(other, DancePatterns.STEP.compiled()).isEmpty(), other);
    }

    @Test void actionsStayTogether() {
        var step = DancePatterns.STEP.compiled();
        assertEquals(List.of("don't jump"), DanceStep.parse("Don't jump!", step).orElseThrow().actions());
        var mixed = DanceStep.parse(" Sneak + Jump, STAND & Dont move and Punch! ", step).orElseThrow();
        assertEquals(List.of("sneak", "jump", "stand", "don't move", "punch"), mixed.actions());
        assertEquals("Sneak + Jump + Stand + Don't move + Punch", mixed.label());
    }
}
