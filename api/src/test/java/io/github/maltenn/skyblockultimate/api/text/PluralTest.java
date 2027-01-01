package io.github.maltenn.skyblockultimate.api.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PluralTest {
    @Test
    void oneAndMany() {
        assertEquals("kill", Plural.of(1, "kill"));
        assertEquals("kills", Plural.of(0, "kill"));
        assertEquals("kills", Plural.of(21, "kill"));
        assertEquals("catch", Plural.of(1, "catch", "catches"));
        assertEquals("catches", Plural.of(2, "catch", "catches"));
    }
}
