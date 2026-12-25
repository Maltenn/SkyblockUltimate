package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class BarnPatternsTest {
    @Test
    void readsTheServersNoticeOnly() {
        var pattern = BarnPatterns.CAP.compiled();
        for (String line : BarnPatterns.CAP.examples()) assertTrue(pattern.matcher(line).matches());
        for (String line : List.of("You caught a Sea Walker.", "Double Hook!", "Sea Creature Chance",
                "Party > Alex: There is not enough space for another Sea Creature!")) {
            assertFalse(pattern.matcher(line).matches());
        }
    }
}
