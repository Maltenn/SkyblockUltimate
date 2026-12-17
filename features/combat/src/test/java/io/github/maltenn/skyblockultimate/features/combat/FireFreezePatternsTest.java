package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FireFreezePatternsTest {
    @Test
    void requiresTheExactBossLine() {
        var pattern = FireFreezePatterns.PROFESSOR.compiled();
        assertTrue(pattern.matcher("[BOSS] The Professor: Oh? You found my Guardians' one weakness?").matches());
        assertFalse(pattern.matcher("[BOSS] The Professor: I was burdened with terrible news recently...").matches());
        assertFalse(pattern.matcher("[BOSS] The Professor: ...I see. You have forced me to use my ultimate technique.").matches());
        assertFalse(pattern.matcher("Party > [MVP+] Alex: Oh? You found my Guardians' one weakness?").matches());
    }
}
