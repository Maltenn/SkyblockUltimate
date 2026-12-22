package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import org.junit.jupiter.api.Test;

class DojoPatternsTest {
    private void check(TextPattern pattern, String... bad) {
        for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        for (String line : bad) assertFalse(pattern.compiled().matcher(line).matches(), line);
    }

    @Test void lines() {
        check(START, "[NPC] Master Tao: Ahhh, here we go!", "Party > A: [NPC] Master Tao: Ahhh, here we go! Let's get you into the Arena.");
        check(TEST, "Test of Force", "Test of Speed OBJECTIVES", "[MVP+] A: Test of Force OBJECTIVES");
        check(END, "CHALLENGE COMPLETED!", "Party > A: CHALLENGE FAILED");
        check(AREA, "⏣ Dragontail");
        check(CHALLENGE, "Challenges", "Challenge: Speed");
        check(DIFFICULTY, "Difficulty:");
        check(POINTS, "Points:", "Purse: 10");
        check(TIME, "Time Left: 11", "Time Elapsed: 1m");
        check(MENU, "Challenge");
        check(TEST_ITEM, "Test of Force OBJECTIVES", "Rank");
        check(RANK, "Rank: S", "Your Rank: (12)");
        check(TAG, "10 pts left", "[Lv1] Zombie");
        check(SWORD, "Wood", MobType.UNDEAD.glyphs() + " Zombie 100/100❤");
        check(PROTECTION, "Master Tao", "Party > A: As you leave the Dojo, Master Tao's protection dissipates.");
        for (String name : FactionQuest.TESTS) {
            assertTrue(TEST.compiled().matcher("Test of " + name + " OBJECTIVES").matches());
            assertTrue(CHALLENGE.compiled().matcher("Challenge: " + name).matches());
            assertTrue(TEST_ITEM.compiled().matcher("Test of " + name).matches());
        }
    }
}
