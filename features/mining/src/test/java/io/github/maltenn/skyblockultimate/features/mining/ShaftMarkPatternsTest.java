package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ShaftMarkPatternsTest {
    @Test
    void wholeWidgetRowsOnly() {
        var pattern = ShaftMarkPatterns.STATUS.compiled();
        for (var type : List.of("Lapis", "Tungsten", "Umber", "Vanguard")) {
            for (var state : List.of("NOT LOOTED", "LOOTED")) {
                var m = pattern.matcher(" " + type + ": " + state);
                assertTrue(m.matches());
                assertEquals(type, m.group("type"));
                assertEquals(state, m.group("state"));
            }
        }
        for (var reject : List.of("Lapis: looted", "Frozen Corpses:", " Lapis: NOT LOOTED yet",
                "Party > Alice: Lapis: LOOTED", "")) assertFalse(pattern.matcher(reject).matches());
    }
}
