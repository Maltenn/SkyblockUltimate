package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class EggSacsTest {
    private final EggSacs eggs = new EggSacs();
    private final Vec3 boss = new Vec3(0, 0, 0);
    private final NameTag shoot = new NameTag(1, " Shoot me! ", new Vec3(15, 10, 0));
    private final NameTag timer = new NameTag(2, "12s 3/4", new Vec3(17, 10, 0));

    private EggSacs.Read read(NameTag... tags) {
        return eggs.read(List.of(tags), boss, 16, 100);
    }

    @Test
    void threeDimensionalPairAndHorizontalMidpoint() {
        assertEquals(1, read(shoot, timer).sacs().size());
        assertTrue(read(shoot, new NameTag(2, timer.text(), new Vec3(15, 12.1, 0))).sacs().isEmpty());
        assertTrue(read(new NameTag(1, shoot.text(), timer.position()), timer).sacs().isEmpty());
        assertTrue(read(shoot).sacs().isEmpty());
        assertTrue(read(timer).sacs().isEmpty());
    }

    @Test
    void baselineThenNewIdsAndMinimum() {
        assertEquals(0, read(shoot, timer).added());
        var other = new NameTag(3, "SHOOT ME!", boss);
        var five = new NameTag(4, " 5s 1/3 ", boss);
        var both = read(shoot, timer, five, other);
        assertEquals(5, both.lowest());
        assertEquals(1, both.added());
        assertTrue(both.sacs().getLast().fresh());
        assertEquals(0, read(five, other).added());
        assertEquals(1, read(shoot, timer).added());
        assertEquals(1, read(shoot, timer, new NameTag(5, shoot.text(), shoot.position())).sacs().size());
    }

    @Test
    void headsReplaceGuessedBox() {
        var sacs = read(shoot, timer).sacs();
        assertEquals(Box.around(shoot.position().add(0, -1.4, 0), 1, 1.2),
                EggSacs.marks(sacs, List.of()).get(1).box());
        var head = new HeadStand(7, Optional.empty(), "", timer.position().add(0, -1.5, 0), OptionalLong.empty());
        var marks = EggSacs.marks(sacs, List.of(head));
        assertEquals(Set.of(7), marks.keySet());
        assertEquals(Box.around(head.position().add(0, 1.4, 0), .7, .7), marks.get(7).box());
    }
}
