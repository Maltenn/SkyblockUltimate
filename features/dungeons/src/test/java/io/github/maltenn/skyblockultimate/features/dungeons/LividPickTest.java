package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.LividPick.Candidate;
import static io.github.maltenn.skyblockultimate.features.dungeons.LividPick.State.*;

class LividPickTest {
    private final LividPick pick = new LividPick();
    private final LividColors.Signal red = LividColors.forBlock("minecraft:red_wool").orElseThrow();
    private final LividColors.Signal blue = LividColors.forBlock("minecraft:blue_wool").orElseThrow();

    private Candidate mob(int id, LividColors color) {
        return new Candidate(id, color == null ? OptionalInt.empty() : OptionalInt.of(color.rgb),
                new Vec3(id, 0, 0), Optional.empty(), id == 9);
    }

    @Test
    void ambiguousUnlessKnownAndNeverEndermen() {
        var one = mob(1, LividColors.RED);
        var two = mob(2, LividColors.RED);
        var end = mob(9, LividColors.RED);
        pick.update(null, List.of(one), 0);
        assertEquals(WAITING, pick.state());
        pick.update(red, List.of(end), 1);
        assertEquals(UNSURE, pick.state());
        pick.update(red, List.of(one, two, end), 2);
        assertEquals(UNSURE, pick.state());
        assertEquals(2, pick.matches());
        pick.update(red, List.of(one, end), 3);
        assertEquals(FOUND, pick.state());
        pick.update(red, List.of(two, one), 4);
        assertEquals(FOUND, pick.state());
        assertEquals(1, pick.pickedId().orElseThrow());
    }

    @Test
    void holdRequiresPresentIdAndSameSignal() {
        var one = mob(1, LividColors.RED);
        var lost = mob(1, null);
        pick.update(red, List.of(one), 1);
        pick.update(red, List.of(lost), 3000);
        assertEquals(HELD, pick.state());
        pick.update(red, List.of(lost), 3001);
        assertEquals(UNSURE, pick.state());
        pick.update(red, List.of(one), 4000);
        pick.update(blue, List.of(one), 4010);
        assertEquals(UNSURE, pick.state());
        pick.update(red, List.of(one), 4020);
        pick.update(red, List.of(), 4030);
        assertEquals(UNSURE, pick.state());
    }

    @Test
    void changeMovesImmediatelyAndPulsesOnce() {
        var both = List.of(mob(1, LividColors.RED), mob(2, LividColors.BLUE));
        pick.update(red, both, 0);
        assertFalse(pick.changed());
        pick.update(blue, both, 1);
        assertTrue(pick.changed());
        assertEquals(2, pick.pickedId().orElseThrow());
        pick.update(blue, both, 2);
        assertFalse(pick.changed());
    }
}
