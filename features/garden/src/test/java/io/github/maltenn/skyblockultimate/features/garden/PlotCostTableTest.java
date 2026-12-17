package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.PlotCostTable.*;
import static io.github.maltenn.skyblockultimate.features.garden.PlotCostTable.Group.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlotCostTableTest {
    @Test void buyingOrder() {
        for (int i = 1; i <= 24; i++) assertEquals("AAAABBBBCCCCCCCCCCCCDDDD".substring(i - 1, i),
                group(Integer.toString(i)).name());
        assertEquals(List.of(1, 2, 4, 8), costs(A));
        assertEquals(List.of(16, 24, 32, 48), costs(B));
        assertEquals(List.of(64, 96, 128, 160, 160, 320, 320, 480, 480, 640, 800, 1120), costs(C));
        assertEquals(List.of(1280, 1600, 1920, 2400), costs(D));
        assertEquals(12103, total());
        assertEquals(1280, nextCost(D, 0));
        assertEquals(1120, nextCost(C, 11));
        assertEquals(12, remaining(A, 2));
        assertEquals(4320, remaining(D, 2));
        assertEquals(0, remaining(C, 12));
    }
}
