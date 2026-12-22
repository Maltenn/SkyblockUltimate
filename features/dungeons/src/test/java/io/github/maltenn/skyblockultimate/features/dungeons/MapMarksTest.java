package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class MapMarksTest {
    private TeamBook.Mate mate(DungeonClass cls, boolean dead, boolean self) {
        return new TeamBook.Mate(cls.display, Optional.of(cls), OptionalInt.empty(), self,
                dead ? TeamBook.State.DEAD : TeamBook.State.ALIVE, OptionalLong.empty(), OptionalLong.empty(),
                OptionalInt.empty(), OptionalLong.empty(), 0, 0, Optional.empty(), OptionalInt.empty());
    }

    @Test void tabOrderAndMismatch() {
        var f = new MapFixtures().tile(0, GREEN).mark(0, "frame");
        for (int i = 1; i <= 4; i++) f.tile(i, 63).mark(i, "player");
        var mates = new ArrayList<TeamBook.Mate>();
        for (var cls : DungeonClass.values()) mates.add(mate(cls, false, cls == DungeonClass.TANK));
        var roster = new MapMarks.Roster(mates);
        var m = MapMarks.place(f.picture(1), f.layout, f.decode(), roster);
        assertFalse(m.unsure());
        assertEquals(List.of("A", "B", "H", "M"), m.players().stream().map(p -> p.cls().letter).toList());
        assertEquals("Mage", m.players().getLast().name());
        mates.set(1, mate(DungeonClass.BERSERK, true, false));
        var dots = MapMarks.place(f.picture(2), f.layout, f.decode(), roster);
        assertTrue(dots.unsure());
        assertTrue(dots.players().stream().allMatch(p -> p.name().isEmpty() && p.cls() == null));
        f.markers.removeLast();
        assertEquals("Healer", MapMarks.place(f.picture(3), f.layout, f.decode(), roster).players().get(1).name());
    }

    @Test void octants() {
        assertEquals("↓", MapMarks.arrow(0));
        assertEquals("↙", MapMarks.arrow(45));
        assertEquals("→", MapMarks.arrow(-90));
        assertEquals("↑", MapMarks.arrow(179));
    }
}
