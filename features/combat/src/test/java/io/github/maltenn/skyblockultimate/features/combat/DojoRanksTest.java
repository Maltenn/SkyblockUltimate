package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DojoRanksTest {
    @Test void bands() {
        assertEquals("F", DojoRanks.rank(199).name());
        assertEquals("D", DojoRanks.rank(200).name());
        assertEquals("A", DojoRanks.rank(999).name());
        assertEquals("S", DojoRanks.rank(1000).name());
        assertEquals(160, DojoRanks.rank(640).remaining());
        assertEquals(0, DojoRanks.rank(1043).remaining());
        assertEquals("White", DojoRanks.belt(999).name());
        assertEquals("Yellow", DojoRanks.belt(1000).name());
        assertEquals("Brown", DojoRanks.belt(6999).name());
        assertEquals("Black", DojoRanks.belt(7000).name());
        assertEquals(1790, DojoRanks.belt(4210).remaining());
        assertEquals("Mastery to A (+188)", DojoRanks.gain(Map.of(DojoTest.Mastery, 612L, DojoTest.Force, 1000L)));
    }
}
