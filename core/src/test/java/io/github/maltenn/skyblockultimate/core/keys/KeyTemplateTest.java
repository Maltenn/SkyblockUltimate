package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class KeyTemplateTest {
    @Test
    void arguments() {
        var lookup = KeyContext.lookup(n -> n.equals("garden.plot") ? " S 4 " : 1e-7, KeyContext.Modifiers.NONE);
        assertEquals("go S 4 0.0000001 { {Bad}", KeyTemplate.fill("go {plot} {a.b_1} { {Bad}", lookup).command());
        assertEquals("go 10", KeyTemplate.fill("go {x}", n -> 10.0).command());
        assertEquals("y", KeyTemplate.fill("go {x} {y}", n -> n.equals("x") ? true : null).missing());
        for (Object bad : List.of("a;b", "§c", "a\nb", "a".repeat(49), "", Double.NaN, List.of())) {
            assertEquals("x", KeyTemplate.fill("go {x}", n -> bad).missing());
        }
        assertNull(KeyTemplate.fill("go " + "a".repeat(249) + "{x}", n -> "12345").command());
    }

    @Test
    void requiresLiteralVerb() {
        for (String command : List.of("/{verb} 1", "go{verb}")) {
            assertEquals("write the command itself, values come after it",
                    assertThrows(IllegalArgumentException.class, () -> KeyVariant.checked(command)).getMessage());
        }
    }
}
