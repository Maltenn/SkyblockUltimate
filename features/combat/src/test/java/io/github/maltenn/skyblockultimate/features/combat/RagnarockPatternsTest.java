package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RagnarockPatternsTest {
    static final String SEA = "The sky darkens and the air thickens. The end times are upon us: Ragnarok is here.";

    @Test
    void needsBothNameAndCancellation() {
        var pattern = RagnarockPatterns.CANCELLED;
        for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches());
        assertTrue(pattern.compiled().matcher("RAGNAROK CANCELLED").matches());
        assertFalse(pattern.compiled().matcher(SEA).matches());
        assertFalse(pattern.compiled().matcher("This ability is on cooldown for 4s.").matches());
        assertFalse(pattern.compiled().matcher("Ragnarok activated!").matches());
        assertFalse(pattern.compiled().matcher("Your cast was cancelled.").matches());
    }
}
