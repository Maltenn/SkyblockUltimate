package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CreatureRoutePatternsTest {
    @Test
    void wholeLinesOnly() {
        for (var pattern : CreatureRoutePatterns.ALL) {
            for (String line : pattern.examples()) {
                var regex = pattern.compiled();
                assertTrue(regex.matcher("  " + line + " ").find());
                assertTrue(regex.matcher(line.replace("'", "’")).matches());
                assertFalse(regex.matcher("Party > " + line).find());
                assertFalse(regex.matcher("Alex: " + line).find());
                assertFalse(regex.matcher(line + "!").find());
                assertFalse(regex.matcher(line.substring(1)).find());
            }
        }
        assertTrue(CreatureRoutePatterns.HOP.compiled().matcher("ribbit").matches());
        assertTrue(CreatureRoutePatterns.WAIT.compiled().matcher("Come and get me!").matches());
        assertFalse(CreatureRoutePatterns.LAST.compiled().matcher("Wow! You caught me.").matches());
    }
}
