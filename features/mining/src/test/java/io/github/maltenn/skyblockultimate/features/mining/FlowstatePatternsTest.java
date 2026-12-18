package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FlowstatePatternsTest {
    @Test
    void onlyServerSuccessLines() {
        var result = FlowstatePatterns.RESULT.compiled();
        for (String count : new String[]{"140", "1,204", "1.204", "1"}) {
            var match = result.matcher("Your Pickobulus destroyed " + count + (count.equals("1") ? " block!" : " blocks!"));
            assertTrue(match.matches());
            assertEquals(count, match.group("count"));
        }
        assertFalse(result.matcher("Your Pickobulus didn't destroy any blocks!").matches());
        assertFalse(result.matcher("Steve: Your Pickobulus destroyed 140 blocks!").matches());
    }
}
