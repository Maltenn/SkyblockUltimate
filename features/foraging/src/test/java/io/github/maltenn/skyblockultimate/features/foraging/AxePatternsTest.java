package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class AxePatternsTest {
    @Test void wholeLore() {
        var pattern = AxePatterns.ABILITY.compiled();
        for (String line : List.of("Ability: Throwing Axe  RIGHT CLICK", "Ability: Throwing Axe RIGHT CLICK",
                "Ability: Throwing Axe", "  \uE000 Ability: Throwing Axe  ", "\u29BE Ability: Throwing Axe")) {
            assertTrue(pattern.matcher(line).matches(), line);
        }
        for (String line : List.of("Ability: Throwing Axes", "Ability: Damage Boost  RIGHT CLICK",
                "throw your Axe at a", "Reduces the cooldown for throwing")) {
            assertFalse(pattern.matcher(line).matches(), line);
        }
    }
}
