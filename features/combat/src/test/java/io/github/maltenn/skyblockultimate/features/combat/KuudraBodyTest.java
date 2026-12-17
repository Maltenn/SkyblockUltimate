package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class KuudraBodyTest {
    private static BodySeen cube(int id, double width) {
        var feet = new Vec3(id, 64, 0);
        return new BodySeen(id, KuudraBody.TYPE, "", feet, Box.around(feet, width, width));
    }

    @Test
    void ignoresSmallEvenWhenKeptAndRejectsOtherTypes() {
        var small = cube(1, 2);
        var other = new BodySeen(2, "minecraft:slime", "", small.position(), cube(2, 20).box());
        assertTrue(KuudraBody.pick(List.of(small, other), OptionalInt.of(1)).isEmpty());
        assertTrue(KuudraBody.pick(List.of(), OptionalInt.empty()).isEmpty());
    }

    @Test
    void prefersKeptThenWidestThenNearest() {
        var kept = cube(1, 8);
        var biggest = cube(2, 15);
        var candidates = List.of(kept, biggest, cube(3, 15));
        assertEquals(15, KuudraBody.width(biggest));
        assertEquals(biggest, KuudraBody.pick(candidates, OptionalInt.empty()).orElseThrow());
        assertEquals(kept, KuudraBody.pick(candidates, OptionalInt.of(1)).orElseThrow());
    }
}
