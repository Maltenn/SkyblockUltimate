package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShootoutMarksTest {
    @Test void typePriorityAndThirds() {
        assertEquals(ShootoutMarks.Type.IRON,ShootoutMarks.type(List.of("minecraft:iron_helmet")));
        assertEquals(ShootoutMarks.Type.GOLD,ShootoutMarks.type(List.of("","minecraft:golden_chestplate")));
        assertEquals(ShootoutMarks.Type.DIAMOND,ShootoutMarks.type(List.of("minecraft:diamond_helmet","minecraft:iron_chestplate")));
        assertNull(ShootoutMarks.type(List.of("minecraft:pumpkin")));
        assertNotEquals(ShootoutMarks.tint(6000,6),ShootoutMarks.tint(4000,6));
        assertNotEquals(ShootoutMarks.tint(4000,6),ShootoutMarks.tint(2000,6));
    }

    @Test void lampTimerAndZombie() {
        var s = new ShootoutMarks();
        var p = ShootoutMarks.LAMPS.getFirst();
        var bodies = List.of(new BodySeen(1,"minecraft:zombie","",p,Box.around(p,1,2)));
        assertTrue(s.shapes(0,p,bodies,i->List.of(),v->Optional.of(false)).isEmpty());
        var result = s.shapes(500,p,bodies,i->List.of("minecraft:leather_helmet"),v->Optional.of(v.equals(p)));
        assertEquals(4,result.size());
        assertEquals("6s",((Shape.Label)result.get(1)).text());
        assertEquals("8s",((Shape.Label)result.get(3)).text());
        assertEquals("5s",((Shape.Label)s.shapes(1500,p,List.of(),i->List.of(),v->Optional.of(v.equals(p))).get(1)).text());
    }
}
