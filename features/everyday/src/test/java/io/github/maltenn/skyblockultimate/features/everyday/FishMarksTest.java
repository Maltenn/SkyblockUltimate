package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class FishMarksTest {
    @Test void onlyDistinctYellowHeads() {
        var f = new FishMarks();
        var p = new Vec3(-80,72,35);
        var heads = List.of(new HeadStand(1,Optional.empty(),FishMarks.YELLOW,p,OptionalLong.empty()),
                new HeadStand(2,Optional.empty(),"other",p,OptionalLong.empty()));
        assertEquals(1,f.shapes(heads).size());
        assertFalse(((Shape.Outline)f.shapes(heads).getFirst()).throughWalls());
        assertEquals(1,f.count());
    }
}
