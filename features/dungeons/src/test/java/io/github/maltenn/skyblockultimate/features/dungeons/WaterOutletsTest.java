package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WaterOutletsTest {
    @Test void evidenceAndPermutation() {
        var outlets = new WaterOutlets();
        int[] wool = {-1,-1,-1,-1,-1};
        assertFalse(outlets.resolve(wool).exact());
        assertArrayEquals(new int[]{0,1,2,3,4}, outlets.resolve(wool).gates());
        outlets.confirm(1, 3);
        assertEquals(3, outlets.resolve(wool).gates()[1]);
        wool[1] = 4;
        assertEquals(4, outlets.resolve(wool).gates()[1]);
        assertTrue(outlets.resolve(new int[]{4,3,2,1,0}).exact());
    }
}
