package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.PlotCostPatterns.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlotCostPatternsTest {
    @Test void examplesAndCapture() {
        var lines = PlotBookTest.capture().items().stream().flatMap(i -> i.lore().stream()).map(String::strip).toList();
        for (var pattern : List.of(ITEM, REQUIREMENT, SHORT, READY)) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            if (pattern != READY) assertTrue(lines.contains(pattern.examples().getFirst()));
        }
        for (String line : List.of("Preset: EMPTY", "Pests: 2", "+5 SkyBlock XP", "Cost:")) {
            assertFalse(ITEM.compiled().matcher(line).matches());
        }
    }
}
