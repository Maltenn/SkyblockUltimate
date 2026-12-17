package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RewardPatternsTest {
    @Test
    void examplesAndTitles() {
        for (var pattern : RewardPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
        }
        for (var line : SlayerLevels.values()) {
            var title = RewardPatterns.REWARDS.compiled().matcher(line.word + " Slayer LVL Rewards");
            assertTrue(title.matches());
            assertEquals(line.word, title.group("word"));
        }
    }

    @Test
    void rejectsOtherActionsAndSpeakers() {
        var claim = RewardPatterns.CLAIMABLE.compiled().asMatchPredicate();
        assertFalse(claim.test("Click to view boss!"));
        assertFalse(claim.test("Click to slay!"));
        assertFalse(claim.test("+2 Health"));
        assertTrue(claim.test("CLICK TO CLAIM!"));
        var phone = RewardPatterns.PHONE.compiled().asMatchPredicate();
        assertFalse(phone.test("[NPC] Jerry: ✆ Hello?"));
        assertFalse(phone.test("[NPC] Maddox: Hello?"));
    }
}
