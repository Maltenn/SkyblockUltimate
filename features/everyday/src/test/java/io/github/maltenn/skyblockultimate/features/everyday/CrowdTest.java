package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.DistanceEnchant.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import java.util.stream.IntStream;

class CrowdTest {
    private final Vec3 self = new Vec3(0, 64, 0);
    private final Crowd crowd = new Crowd();

    private BodySeen body(int id, DistanceEnchant kind, String variant, double height) {
        var pos = self.add(0, height, 0);
        return new BodySeen(id, kind.bodyType(), variant, pos, Box.around(pos, 1, 1));
    }

    private int players(double height) {
        return crowd.count(List.of(body(1, LEGION, "real", height),
                body(2, LEGION, "npc", 1), body(3, LEGION, "", 1)), self, LEGION).counted();
    }

    @Test
    void inclusiveEntryAndExitDistancesAndReset() {
        assertEquals(0, players(30.1));
        assertEquals(1, players(29.9));
        assertEquals(1, players(30.6));
        assertEquals(1, players(31));
        assertEquals(0, players(31.1));
        assertEquals(1, players(30));
        crowd.reset();
        assertEquals(0, players(30.6));
    }

    @Test
    void retainsTotalAboveCap() {
        var group = IntStream.range(0, 25).mapToObj(i -> body(i, LEGION, "real", 1)).toList();
        assertEquals(new Crowd.Count(20, 25), crowd.count(group, self, LEGION));
    }

    @Test
    void ownHookIsOptional() {
        var hooks = List.of(body(1, BOBBIN, "own", 2), body(2, BOBBIN, "", 3), body(3, BOBBIN, "npc", 1));
        assertEquals(2, crowd.count(hooks, self, BOBBIN).counted());
        assertEquals(1, crowd.count(hooks, self, BOBBIN, false).counted());
    }
}
