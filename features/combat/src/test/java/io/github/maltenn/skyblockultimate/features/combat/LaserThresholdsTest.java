package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class LaserThresholdsTest {
    @Test
    void sortsFractionsAndDecimalsAndFallsBackAsAUnit() {
        assertEquals(List.of(5.0 / 6, .5, .1667), LaserThresholds.parse("1/2, 0.1667,5/6"));
        for (String invalid : List.of(LaserThresholds.DEFAULT, "", "bad", "0", "1", "7/6", ".2,1/0", ".2,", "NaN")) {
            assertEquals(List.of(5.0 / 6, .5, 1.0 / 6), LaserThresholds.parse(invalid));
        }
    }
}
