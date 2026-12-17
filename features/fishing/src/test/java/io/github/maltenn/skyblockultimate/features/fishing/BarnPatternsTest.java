package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class BarnPatternsTest {
    @Test
    void noticeNeedsBothTerms() {
        var pattern = BarnPatterns.CAP.compiled();
        for (String line : BarnPatterns.CAP.examples()) assertTrue(pattern.matcher(line).matches());
        assertTrue(pattern.matcher("SEA CREATURE CAP reached").matches());
        for (String line : List.of("You caught a Sea Walker.", "Double Hook!", "Sea Creature Chance",
                "Maximum fishing level", "Sea Creature captain")) assertFalse(pattern.matcher(line).matches());
    }
}
